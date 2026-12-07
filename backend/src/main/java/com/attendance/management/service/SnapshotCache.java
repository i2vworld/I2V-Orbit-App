package com.attendance.management.service;

import com.attendance.management.security.WorkspaceAccessContext;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Shared cache for the expensive read-only scans over the legacy Azure SQL
 * heap. Entries are served immediately; once an entry passes its TTL it is
 * still returned while a virtual thread recomputes it in the background, so a
 * request never waits on a scan it has already paid for.
 *
 * <p>Only the small, fully-built response objects are stored. The optional
 * disk copy lets the API answer instantly after a restart; the first request
 * for a restored entry also triggers a background refresh, so stale files are
 * never served indefinitely.</p>
 */
@Component
public class SnapshotCache {

    private static final Logger log = LoggerFactory.getLogger(SnapshotCache.class);
    private static final long MAX_DISK_AGE_MILLIS = 7L * 24 * 60 * 60 * 1000;

    private final ObjectMapper mapper;
    private final Path directory;
    private final long ttlMillis;
    private final int maxEntries;

    private final Object lock = new Object();
    private final Map<String, CacheEntry<?>> entries =
            new LinkedHashMap<String, CacheEntry<?>>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CacheEntry<?>> eldest) {
                    return size() > maxEntries;
                }
            };
    private final Set<String> refreshing = new HashSet<>();
    private final Map<String, Object> monitors = new LinkedHashMap<>();

    public SnapshotCache(
            ObjectMapper mapper,
            @Value("${app.snapshot.dir:}") String directory,
            @Value("${app.snapshot.ttl-ms:300000}") long ttlMillis,
            @Value("${app.snapshot.max-entries:40}") int maxEntries) {
        this.mapper = mapper;
        this.ttlMillis = Math.max(ttlMillis, 1_000L);
        this.maxEntries = Math.max(maxEntries, 1);
        this.directory = prepareDirectory(directory);
    }

    public JavaType type(Class<?> raw, Class<?>... parameters) {
        return parameters.length == 0
                ? mapper.getTypeFactory().constructType(raw)
                : mapper.getTypeFactory().constructParametricType(raw, parameters);
    }

    /**
     * Returns the cached value, loading it synchronously on a miss or
     * returning a stale value immediately while refreshing it in the
     * background.
     */
    public <V> V get(String key, JavaType type, Supplier<V> loader, boolean persistent) {
        // The security context is not propagated to virtual threads. Only the
        // organization-wide scope may refresh in the background; a scoped
        // entry must be recomputed on the request thread so its Hibernate
        // filter remains active.
        boolean backgroundRefreshAllowed = WorkspaceAccessContext.current().allEmployees();
        CacheEntry<V> entry = lookup(key, type);
        if (entry != null && !isExpired(entry)) {
            return entry.value;
        }
        if (entry != null && backgroundRefreshAllowed) {
            refreshAsync(key, type, loader, persistent);
            return entry.value;
        }

        Object monitor;
        synchronized (lock) {
            monitor = monitors.computeIfAbsent(key, ignored -> new Object());
        }
        try {
            synchronized (monitor) {
                entry = lookup(key, type);
                if (entry != null && !isExpired(entry)) {
                    return entry.value;
                }
                if (entry != null && backgroundRefreshAllowed) {
                    refreshAsync(key, type, loader, persistent);
                    return entry.value;
                }
                V value = loader.get();
                store(key, type, value, persistent);
                return value;
            }
        } finally {
            synchronized (lock) {
                monitors.remove(key, monitor);
            }
        }
    }

    private <V> CacheEntry<V> lookup(String key, JavaType type) {
        synchronized (lock) {
            @SuppressWarnings("unchecked")
            CacheEntry<V> entry = (CacheEntry<V>) entries.get(key);
            if (entry != null) {
                return entry;
            }
        }
        return loadFromDisk(key, type);
    }

    private boolean isExpired(CacheEntry<?> entry) {
        return System.currentTimeMillis() - entry.createdAt >= ttlMillis;
    }

    private <V> void store(String key, JavaType type, V value, boolean persistent) {
        synchronized (lock) {
            entries.put(key, new CacheEntry<>(value, System.currentTimeMillis()));
        }
        if (persistent && directory != null) {
            writeToDisk(key, type, value);
        }
    }

    private <V> void refreshAsync(
            String key, JavaType type, Supplier<V> loader, boolean persistent) {
        synchronized (lock) {
            if (!refreshing.add(key)) {
                return;
            }
        }
        Thread.ofVirtual().name("snapshot-refresh").start(() -> {
            long startedAt = System.nanoTime();
            try {
                V value = loader.get();
                store(key, type, value, persistent);
                log.debug("Snapshot refresh completed in {} ms",
                        (System.nanoTime() - startedAt) / 1_000_000);
            } catch (RuntimeException ex) {
                log.warn("Snapshot refresh failed; keeping the previous value: {}",
                        ex.getMessage());
            } finally {
                synchronized (lock) {
                    refreshing.remove(key);
                }
            }
        });
    }

    private <V> CacheEntry<V> loadFromDisk(String key, JavaType type) {
        if (directory == null) {
            return null;
        }
        Path file = fileFor(key);
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            long savedAt = Files.getLastModifiedTime(file).toMillis();
            if (System.currentTimeMillis() - savedAt > MAX_DISK_AGE_MILLIS) {
                Files.deleteIfExists(file);
                return null;
            }
            V value = mapper.readerFor(type).readValue(file.toFile());
            CacheEntry<V> entry = new CacheEntry<>(value, savedAt);
            synchronized (lock) {
                @SuppressWarnings("unchecked")
                CacheEntry<V> existing = (CacheEntry<V>) entries.get(key);
                if (existing != null && existing.createdAt >= savedAt) {
                    return existing;
                }
                entries.put(key, entry);
            }
            return entry;
        } catch (IOException | RuntimeException ex) {
            log.warn("Ignoring unreadable snapshot file {}: {}", file, ex.getMessage());
            try {
                Files.deleteIfExists(file);
            } catch (IOException ignored) {
                // Nothing else to do; the cache simply starts cold.
            }
            return null;
        }
    }

    private <V> void writeToDisk(String key, JavaType type, V value) {
        Path temp = null;
        try {
            Path target = fileFor(key);
            temp = Files.createTempFile(directory, "snapshot-", ".tmp");
            mapper.writerFor(type).writeValue(temp.toFile(), value);
            try {
                Files.move(temp, target,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException ex) {
            log.warn("Could not persist snapshot cache: {}", ex.getMessage());
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                    // The temporary file will be cleaned up by the OS.
                }
            }
        }
    }

    private Path fileFor(String key) {
        return directory.resolve(sha256(key) + ".json");
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    private static Path prepareDirectory(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            Path path = Path.of(value.trim()).toAbsolutePath().normalize();
            Files.createDirectories(path);
            return path;
        } catch (IOException | RuntimeException ex) {
            log.warn("Snapshot persistence disabled: {}", ex.getMessage());
            return null;
        }
    }

    private record CacheEntry<V>(V value, long createdAt) {
    }
}

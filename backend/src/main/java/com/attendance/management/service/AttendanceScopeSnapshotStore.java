package com.attendance.management.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;

/**
 * Small in-memory snapshot of the legacy attendance heap for non-admin
 * workspaces (an employee's own rows or a manager's visible team).
 *
 * <p>dbo.Attendence has no indexes and every column is nvarchar(max). The
 * existing service issues several aggregate queries per page, and each one
 * rescans the whole heap (often 10-30 seconds). For a scoped user we instead
 * read their matching rows once into memory, then answer metadata, hierarchy,
 * summary and record requests from that snapshot. The snapshot uses only the
 * explicit visible usernames supplied by the workspace scope, so it is safe to
 * refresh on a background virtual thread without relying on request security
 * context.</p>
 */
@Component
public class AttendanceScopeSnapshotStore {

    private static final Logger log = LoggerFactory.getLogger(AttendanceScopeSnapshotStore.class);
    private static final int MAX_PARAMETERS_PER_QUERY = 500;
    private static final int MAX_CACHE_ENTRIES = 1_500;
    private static final String ROW_COLUMNS = """
            _id, Date, AttendenceStatus, PunchInTime, PunchOutTime, Duration,
            UserName, UserFirstName, AttendenceLocalId,
            L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name,
            PunchInLatitude, PunchInLongitude, PunchOutLatitude, PunchOutLongitude
            """;

    private final JdbcTemplate jdbc;
    private final long ttlMillis;
    private final ConcurrentHashMap<String, CacheEntry> cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CompletableFuture<Snapshot>> inFlight =
            new ConcurrentHashMap<>();
    private final Set<String> refreshing = ConcurrentHashMap.newKeySet();

    public AttendanceScopeSnapshotStore(
            JdbcTemplate jdbc,
            @Value("${app.snapshot.ttl-ms:300000}") long ttlMillis) {
        this.jdbc = jdbc;
        this.ttlMillis = Math.max(ttlMillis, 1_000L);
    }

    public Snapshot get(Collection<String> allowedUsers) {
        List<String> users = normalizeUsers(allowedUsers);
        if (users.isEmpty()) {
            return Snapshot.EMPTY;
        }
        String key = String.join("\u001f", users);
        long now = System.currentTimeMillis();
        CacheEntry cached = cache.get(key);
        if (cached != null) {
            if (now - cached.loadedAt() < ttlMillis) {
                return cached.snapshot();
            }
            // Serve the stale scoped snapshot immediately and refresh it in a
            // background thread. The loader uses explicit usernames, not the
            // request's Hibernate security context.
            refreshAsync(key, users);
            return cached.snapshot();
        }

        CompletableFuture<Snapshot> mine = new CompletableFuture<>();
        CompletableFuture<Snapshot> existing = inFlight.putIfAbsent(key, mine);
        if (existing == null) {
            try {
                Snapshot snapshot = load(users);
                cache.put(key, new CacheEntry(snapshot, System.currentTimeMillis()));
                pruneIfNeeded();
                mine.complete(snapshot);
                return snapshot;
            } catch (RuntimeException | Error ex) {
                mine.completeExceptionally(ex);
                throw ex;
            } finally {
                inFlight.remove(key, mine);
            }
        }
        try {
            return existing.get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Attendance snapshot load interrupted.", ex);
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("Attendance snapshot load failed.", cause);
        }
    }

    private void refreshAsync(String key, List<String> users) {
        if (!refreshing.add(key)) {
            return;
        }
        Thread.ofVirtual().name("attendance-scope-refresh").start(() -> {
            long startedAt = System.nanoTime();
            try {
                Snapshot snapshot = load(users);
                cache.put(key, new CacheEntry(snapshot, System.currentTimeMillis()));
                log.debug("Attendance scoped snapshot refreshed in {} ms ({} rows, {} user(s))",
                        (System.nanoTime() - startedAt) / 1_000_000,
                        snapshot.rows().size(), users.size());
            } catch (RuntimeException ex) {
                log.warn("Attendance scoped snapshot refresh failed; keeping the previous value: {}",
                        ex.getMessage());
            } finally {
                refreshing.remove(key);
            }
        });
    }

    private Snapshot load(List<String> users) {
        long startedAt = System.nanoTime();
        List<Row> rows = new ArrayList<>();
        for (int from = 0; from < users.size(); from += MAX_PARAMETERS_PER_QUERY) {
            List<String> chunk = users.subList(
                    from, Math.min(users.size(), from + MAX_PARAMETERS_PER_QUERY));
            String placeholders = String.join(",", Collections.nCopies(chunk.size(), "?"));
            String sql = "SELECT " + ROW_COLUMNS
                    + " FROM dbo.Attendence WHERE lower(UserName) IN (" + placeholders + ")";
            Object[] args = chunk.toArray();
            rows.addAll(jdbc.query(sql, (result, rowNum) -> new Row(
                    result.getString("_id"),
                    result.getString("Date"),
                    result.getString("AttendenceStatus"),
                    result.getString("PunchInTime"),
                    result.getString("PunchOutTime"),
                    result.getString("Duration"),
                    result.getString("UserName"),
                    result.getString("UserFirstName"),
                    result.getString("AttendenceLocalId"),
                    result.getString("L1Id"),
                    result.getString("L1Name"),
                    result.getString("L2Id"),
                    result.getString("L2Name"),
                    result.getString("L3Id"),
                    result.getString("L3Name"),
                    result.getString("L4Id"),
                    result.getString("L4Name"),
                    result.getString("L5Id"),
                    result.getString("L5Name"),
                    result.getString("PunchInLatitude"),
                    result.getString("PunchInLongitude"),
                    result.getString("PunchOutLatitude"),
                    result.getString("PunchOutLongitude")
            ), args));
        }
        long millis = (System.nanoTime() - startedAt) / 1_000_000;
        log.info("Attendance scoped snapshot loaded in {} ms ({} rows, {} user(s))",
                millis, rows.size(), users.size());
        return new Snapshot(rows);
    }

    private void pruneIfNeeded() {
        if (cache.size() <= MAX_CACHE_ENTRIES) {
            return;
        }
        long cutoff = System.currentTimeMillis() - Math.max(ttlMillis * 4, 3_600_000L);
        cache.entrySet().removeIf(entry -> entry.getValue().loadedAt() < cutoff);
        if (cache.size() > MAX_CACHE_ENTRIES) {
            cache.clear();
        }
    }

    private static List<String> normalizeUsers(Collection<String> allowedUsers) {
        if (allowedUsers == null || allowedUsers.isEmpty()) {
            return List.of();
        }
        Set<String> normalized = new TreeSet<>(Comparator.naturalOrder());
        for (String value : allowedUsers) {
            if (value == null) {
                continue;
            }
            String name = value.trim().toLowerCase(Locale.ROOT);
            if (!name.isEmpty()) {
                normalized.add(name);
            }
        }
        return List.copyOf(normalized);
    }

    public record Snapshot(List<Row> rows) {
        public static final Snapshot EMPTY = new Snapshot(List.of());

        public Snapshot {
            rows = List.copyOf(rows);
        }
    }

    public record Row(
            String id,
            String attendanceDate,
            String attendanceStatus,
            String punchInTime,
            String punchOutTime,
            String duration,
            String userName,
            String userFirstName,
            String attendanceLocalId,
            String l1Id,
            String l1Name,
            String l2Id,
            String l2Name,
            String l3Id,
            String l3Name,
            String l4Id,
            String l4Name,
            String l5Id,
            String l5Name,
            String punchInLatitude,
            String punchInLongitude,
            String punchOutLatitude,
            String punchOutLongitude
    ) {
    }

    private record CacheEntry(Snapshot snapshot, long loadedAt) {
    }
}

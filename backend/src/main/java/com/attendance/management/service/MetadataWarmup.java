package com.attendance.management.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * The legacy attendance table is a heap with no indexes. Its first cold scan
 * can take several seconds, so warm the SQL Server buffer cache in the
 * background after startup without delaying the availability of the API.
 */
@ConditionalOnProperty(prefix = "app.warmup", name = "enabled", havingValue = "true", matchIfMissing = true)
@Component
public class MetadataWarmup {

    private static final Logger log = LoggerFactory.getLogger(MetadataWarmup.class);

    private final AttendanceService attendanceService;

    public MetadataWarmup(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void warmMetadata() {
        Thread.ofVirtual().name("attendance-metadata-warmup").start(() -> {
            long startedAt = System.nanoTime();
            try {
                attendanceService.getMeta();
                long millis = (System.nanoTime() - startedAt) / 1_000_000;
                log.info("Attendance metadata warm-up completed and cached in {} ms", millis);

                attendanceService.refreshDefaultSnapshot();
            } catch (RuntimeException ex) {
                log.warn("Attendance metadata warm-up failed; the API will retry on first request: {}",
                        ex.getMessage());
            }
        });
    }
}

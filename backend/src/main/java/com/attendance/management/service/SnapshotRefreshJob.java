package com.attendance.management.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Keeps the latest-day snapshots warm even when nobody is using the app, so
 * the first user after a quiet period is not the one paying for the heap
 * scans. The work runs on a virtual thread so it never blocks the scheduler.
 */
@ConditionalOnProperty(prefix = "app.warmup", name = "enabled", havingValue = "true", matchIfMissing = true)
@Component
public class SnapshotRefreshJob {

    private static final Logger log = LoggerFactory.getLogger(SnapshotRefreshJob.class);

    private final AttendanceService attendanceService;
    private final ActivityService activityService;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public SnapshotRefreshJob(AttendanceService attendanceService,
                              ActivityService activityService) {
        this.attendanceService = attendanceService;
        this.activityService = activityService;
    }

    @Scheduled(
            initialDelayString = "${app.snapshot.refresh-ms:600000}",
            fixedDelayString = "${app.snapshot.refresh-ms:600000}")
    public void refreshSnapshots() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        Thread.ofVirtual().name("snapshot-refresh-job").start(() -> {
            try {
                attendanceService.refreshDefaultSnapshot();
            } catch (RuntimeException ex) {
                log.warn("Scheduled attendance snapshot refresh failed: {}", ex.getMessage());
            }
            try {
                activityService.refreshDefaultFeed();
            } catch (RuntimeException ex) {
                log.warn("Scheduled activity snapshot refresh failed: {}", ex.getMessage());
            } finally {
                running.set(false);
            }
        });
    }
}

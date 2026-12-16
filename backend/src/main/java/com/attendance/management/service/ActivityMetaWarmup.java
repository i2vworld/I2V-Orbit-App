package com.attendance.management.service;

import com.attendance.management.dto.ActivityMetaDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * The GeneralActivities heap has no indexes, so the first meta call runs five
 * expensive scans and the first analysis call transfers the whole JsonData
 * payload. Warm the cache and the default analysis ranges (MTD and YTD) in the
 * background after startup so the first page load is already fast.
 */
@ConditionalOnProperty(prefix = "app.warmup", name = "enabled", havingValue = "true", matchIfMissing = true)
@Component
public class ActivityMetaWarmup {

    private static final Logger log = LoggerFactory.getLogger(ActivityMetaWarmup.class);

    private final ActivityService activityService;

    public ActivityMetaWarmup(ActivityService activityService) {
        this.activityService = activityService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void warmMeta() {
        Thread.ofVirtual().name("activity-meta-warmup").start(() -> {
            long startedAt = System.nanoTime();
            try {
                ActivityMetaDto meta = activityService.meta();
                log.info("Activity metadata warm-up completed and cached in {} ms",
                        (System.nanoTime() - startedAt) / 1_000_000);

                if (meta.latestDate() != null) {
                    LocalDate latest = LocalDate.parse(meta.latestDate());
                    LocalDate monthStart = latest.withDayOfMonth(1);
                    LocalDate yearStart = latest.withDayOfYear(1);

                    // The feed is what users open first; warm it before the
                    // heavier month/year analysis ranges.
                    activityService.refreshDefaultFeed();
                    activityService.refreshDefaultMap();

                    long summaryStartedAt = System.nanoTime();
                    activityService.summary(monthStart, latest, null, null, null, null, null);
                    log.info("Activity MTD summary pre-warmed in {} ms",
                            (System.nanoTime() - summaryStartedAt) / 1_000_000);

                    summaryStartedAt = System.nanoTime();
                    activityService.summary(yearStart, latest, null, null, null, null, null);
                    log.info("Activity YTD summary pre-warmed in {} ms",
                            (System.nanoTime() - summaryStartedAt) / 1_000_000);
                }
            } catch (RuntimeException ex) {
                log.warn("Activity warm-up failed; the API will retry on first request: {}",
                        ex.getMessage());
            }
        });
    }
}

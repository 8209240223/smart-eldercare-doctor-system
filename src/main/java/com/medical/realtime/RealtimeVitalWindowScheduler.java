package com.medical.realtime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Executes Stage 1 Redis-window rules independently from device-upload requests. */
@Component
public class RealtimeVitalWindowScheduler {

    private static final Logger log = LoggerFactory.getLogger(RealtimeVitalWindowScheduler.class);

    private final RealtimeVitalWindowService realtimeVitalWindowService;

    public RealtimeVitalWindowScheduler(RealtimeVitalWindowService realtimeVitalWindowService) {
        this.realtimeVitalWindowService = realtimeVitalWindowService;
    }

    @Scheduled(fixedDelayString = "${realtime.vitals.evaluation-interval-ms:10000}")
    public void evaluate() {
        try {
            int warnings = realtimeVitalWindowService.evaluateActiveWindows();
            if (warnings > 0) {
                log.info("Redis real-time window generated {} warning(s)", warnings);
            }
        } catch (Exception exception) {
            log.error("Redis real-time window evaluation failed", exception);
        }
    }
}
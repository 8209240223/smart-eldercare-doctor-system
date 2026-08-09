package com.medical.realtime;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 实时窗口对外展示的快照。 */
public record RealtimeVitalWindowSnapshot(
        Long elderId,
        Integer dataType,
        String metricCode,
        int sampleCount,
        int abnormalSampleCount,
        BigDecimal latestValue,
        LocalDateTime latestMeasureTime,
        boolean thresholdReached,
        long windowSeconds) {
}

package com.medical.realtime;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 进入实时窗口的单条体征样本。 */
public record RealtimeVitalSample(
        Long dataId,
        Long elderId,
        Integer dataType,
        BigDecimal value,
        String metricCode,
        LocalDateTime measureTime,
        boolean abnormal) {
}

package com.medical.realtime;

import com.medical.common.constant.RedisKeyConstant;
import com.medical.entity.VitalSignData;
import com.medical.service.WarningService;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Stage 1 real-time calculation engine backed by Redis sorted sets.
 *
 * <p>Each elder/metric pair owns one sliding-window sorted set. Device ingestion only
 * records state; {@link RealtimeVitalWindowScheduler} evaluates active windows on a
 * schedule and emits deduplicated warnings through the existing warning service.</p>
 */
@Service
public class RealtimeVitalWindowService {

    private static final ZoneId ZONE_ID = ZoneId.of("Asia/Shanghai");

    private final StringRedisTemplate stringRedisTemplate;
    private final RealtimeVitalProperties properties;
    private final WarningService warningService;

    public RealtimeVitalWindowService(StringRedisTemplate stringRedisTemplate,
                                      RealtimeVitalProperties properties,
                                      WarningService warningService) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.properties = properties;
        this.warningService = warningService;
    }

    /** Adds a persisted vital record to the Redis window. Rule calculation is scheduled. */
    public boolean process(VitalSignData data) {
        if (!properties.isEnabled() || !supports(data)) {
            return false;
        }

        long timestamp = toEpochMillis(data.getMeasureTime());
        String windowKey = RedisKeyConstant.buildRealtimeVitalWindowKey(data.getElderId(), data.getDataType());
        String member = encode(data, timestamp);
        long cutoff = timestamp - TimeUnit.SECONDS.toMillis(Math.max(1, properties.getWindowSeconds()));

        stringRedisTemplate.opsForZSet().add(windowKey, member, timestamp);
        stringRedisTemplate.opsForZSet().removeRangeByScore(windowKey, Double.NEGATIVE_INFINITY, cutoff - 1);
        stringRedisTemplate.expire(windowKey, stateTtl(), TimeUnit.SECONDS);
        stringRedisTemplate.opsForSet().add(RedisKeyConstant.REALTIME_VITAL_ACTIVE_WINDOWS_KEY, windowKey);
        stringRedisTemplate.expire(RedisKeyConstant.REALTIME_VITAL_ACTIVE_WINDOWS_KEY, stateTtl(), TimeUnit.SECONDS);
        return true;
    }

    /** Evaluates all windows registered by ingestion. Invoked by the scheduled job. */
    public int evaluateActiveWindows() {
        if (!properties.isEnabled()) {
            return 0;
        }
        Set<String> windowKeys = stringRedisTemplate.opsForSet()
                .members(RedisKeyConstant.REALTIME_VITAL_ACTIVE_WINDOWS_KEY);
        if (windowKeys == null || windowKeys.isEmpty()) {
            return 0;
        }

        int warningCount = 0;
        for (String windowKey : windowKeys) {
            WindowIdentity identity = parseWindowKey(windowKey);
            if (identity == null || Boolean.FALSE.equals(stringRedisTemplate.hasKey(windowKey))) {
                stringRedisTemplate.opsForSet().remove(RedisKeyConstant.REALTIME_VITAL_ACTIVE_WINDOWS_KEY, windowKey);
                continue;
            }
            if (evaluateWindow(identity)) {
                warningCount++;
            }
        }
        return warningCount;
    }

    /** Returns the current sliding-window view for one elder. */
    public List<RealtimeVitalWindowSnapshot> snapshots(Long elderId) {
        if (elderId == null || elderId <= 0) {
            return List.of();
        }
        List<RealtimeVitalWindowSnapshot> result = new ArrayList<>();
        for (int dataType = 1; dataType <= 7; dataType++) {
            final int currentDataType = dataType;
            String metricCode = metricCode(currentDataType);
            String windowKey = RedisKeyConstant.buildRealtimeVitalWindowKey(elderId, currentDataType);
            List<SampleValue> samples = readWindow(windowKey);
            if (samples.isEmpty()) {
                continue;
            }
            SampleValue latest = samples.stream()
                    .max(Comparator.comparingLong(SampleValue::timestamp))
                    .orElse(samples.get(samples.size() - 1));
            int abnormalCount = (int) samples.stream()
                    .filter(sample -> sample.abnormalFlag() == 1
                            || isDefaultThresholdExceeded(currentDataType, sample.value()))
                    .count();
            result.add(new RealtimeVitalWindowSnapshot(
                    elderId,
                    currentDataType,
                    metricCode,
                    samples.size(),
                    abnormalCount,
                    BigDecimal.valueOf(latest.value()),
                    LocalDateTime.ofInstant(Instant.ofEpochMilli(latest.timestamp()), ZONE_ID),
                    abnormalCount >= Math.max(1, properties.getMinAbnormalSamples()),
                    properties.getWindowSeconds()
            ));
        }
        return result;
    }

    public Map<String, Object> engineStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("enabled", properties.isEnabled());
        status.put("engine", "redis-scheduled-window");
        status.put("windowSeconds", properties.getWindowSeconds());
        status.put("minAbnormalSamples", properties.getMinAbnormalSamples());
        status.put("warningCooldownSeconds", properties.getWarningCooldownSeconds());
        status.put("stateTtlSeconds", properties.getStateTtlSeconds());
        status.put("pushChannel", "redis-pubsub-sse");
        return status;
    }

    private boolean evaluateWindow(WindowIdentity identity) {
        List<SampleValue> samples = readWindow(identity.windowKey());
        if (samples.isEmpty()) {
            return false;
        }
        int abnormalCount = (int) samples.stream()
                .filter(sample -> sample.abnormalFlag() == 1
                        || isDefaultThresholdExceeded(identity.dataType(), sample.value()))
                .count();
        if (abnormalCount < Math.max(1, properties.getMinAbnormalSamples())) {
            return false;
        }

        String cooldownKey = RedisKeyConstant.buildRealtimeVitalCooldownKey(identity.elderId(), identity.dataType());
        Boolean acquired = stringRedisTemplate.opsForValue().setIfAbsent(
                cooldownKey,
                String.valueOf(System.currentTimeMillis()),
                Math.max(1, properties.getWarningCooldownSeconds()),
                TimeUnit.SECONDS);
        if (!Boolean.TRUE.equals(acquired)) {
            return false;
        }

        SampleValue latest = samples.stream()
                .max(Comparator.comparingLong(SampleValue::timestamp))
                .orElse(samples.get(samples.size() - 1));
        String label = metricLabel(identity.dataType());
        long windowMinutes = Math.max(1L, properties.getWindowSeconds() / 60L);
        Long id = warningService.createRealtimeWindowWarning(
                identity.elderId(),
                warningType(identity.dataType()),
                warningLevel(identity.dataType(), BigDecimal.valueOf(latest.value())),
                "Continuous " + label + " abnormality (real time)",
                "Within the latest " + windowMinutes + " minute sliding window, "
                        + abnormalCount + " abnormal " + label + " samples were detected; latest value: "
                        + BigDecimal.valueOf(latest.value()).stripTrailingZeros().toPlainString() + ".",
                BigDecimal.valueOf(latest.value()).stripTrailingZeros().toPlainString(),
                "At least " + Math.max(1, properties.getMinAbnormalSamples()) + " abnormal samples / "
                        + windowMinutes + " minutes"
        );
        if (id == null) {
            stringRedisTemplate.delete(cooldownKey);
            return false;
        }
        return true;
    }

    private List<SampleValue> readWindow(String windowKey) {
        long now = System.currentTimeMillis();
        long cutoff = now - TimeUnit.SECONDS.toMillis(Math.max(1, properties.getWindowSeconds()));
        stringRedisTemplate.opsForZSet().removeRangeByScore(windowKey, Double.NEGATIVE_INFINITY, cutoff - 1);
        Set<String> members = stringRedisTemplate.opsForZSet().rangeByScore(windowKey, cutoff, now);
        List<SampleValue> samples = new ArrayList<>();
        if (members == null) {
            return samples;
        }
        for (String member : members) {
            SampleValue sample = decode(member);
            if (sample != null) {
                samples.add(sample);
            }
        }
        return samples;
    }

    private boolean supports(VitalSignData data) {
        return data != null && data.getElderId() != null && data.getDataType() != null
                && data.getDataValue() != null && metricCode(data.getDataType()) != null;
    }

    private long toEpochMillis(LocalDateTime value) {
        LocalDateTime time = value == null ? LocalDateTime.now() : value;
        return time.atZone(ZONE_ID).toInstant().toEpochMilli();
    }

    private long stateTtl() {
        return Math.max(properties.getStateTtlSeconds(), properties.getWindowSeconds());
    }

    private String encode(VitalSignData data, long timestamp) {
        long id = data.getId() == null ? timestamp : data.getId();
        int abnormalFlag = data.getIsAbnormal() == null ? 0 : data.getIsAbnormal();
        return id + "|" + data.getDataValue().toPlainString() + "|" + timestamp + "|" + abnormalFlag;
    }

    private SampleValue decode(String member) {
        String[] parts = member.split("\\|", -1);
        if (parts.length != 4) {
            return null;
        }
        try {
            return new SampleValue(Double.parseDouble(parts[1]), Long.parseLong(parts[2]), Integer.parseInt(parts[3]));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private WindowIdentity parseWindowKey(String key) {
        String prefix = RedisKeyConstant.REALTIME_VITAL_WINDOW_KEY;
        if (key == null || !key.startsWith(prefix)) {
            return null;
        }
        String[] parts = key.substring(prefix.length()).split(":");
        if (parts.length != 2) {
            return null;
        }
        try {
            long elderId = Long.parseLong(parts[0]);
            int dataType = Integer.parseInt(parts[1]);
            return metricCode(dataType) == null ? null : new WindowIdentity(elderId, dataType, key);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private boolean isDefaultThresholdExceeded(int dataType, double value) {
        return switch (dataType) {
            case 1 -> value >= 180;
            case 2 -> value >= 110;
            case 3 -> value >= 120 || value <= 50;
            case 4, 5 -> value >= 11.1;
            case 6 -> value < 90;
            case 7 -> value >= 38.5;
            default -> false;
        };
    }

    private int warningLevel(int dataType, BigDecimal value) {
        double number = value.doubleValue();
        return switch (dataType) {
            case 1 -> number >= 200 ? 3 : 2;
            case 2 -> number >= 120 ? 3 : 2;
            case 3 -> number >= 150 || number <= 40 ? 3 : 2;
            case 4, 5 -> number >= 13.9 ? 3 : 2;
            case 6 -> number < 85 ? 3 : 2;
            case 7 -> number >= 39.0 ? 3 : 2;
            default -> 1;
        };
    }

    private int warningType(int dataType) {
        return switch (dataType) {
            case 1, 2 -> 1;
            case 4, 5 -> 2;
            case 3 -> 3;
            case 7 -> 4;
            default -> 7;
        };
    }

    private String metricCode(int dataType) {
        return switch (dataType) {
            case 1 -> "systolic";
            case 2 -> "diastolic";
            case 3 -> "heartRate";
            case 4 -> "bloodSugarFasting";
            case 5 -> "bloodSugarPostprandial";
            case 6 -> "spo2";
            case 7 -> "temperature";
            default -> null;
        };
    }

    private String metricLabel(int dataType) {
        return switch (dataType) {
            case 1 -> "systolic blood pressure";
            case 2 -> "diastolic blood pressure";
            case 3 -> "heart rate";
            case 4 -> "fasting blood glucose";
            case 5 -> "postprandial blood glucose";
            case 6 -> "blood oxygen saturation";
            case 7 -> "body temperature";
            default -> "vital sign";
        };
    }

    private record SampleValue(double value, long timestamp, int abnormalFlag) {
    }

    private record WindowIdentity(long elderId, int dataType, String windowKey) {
    }
}
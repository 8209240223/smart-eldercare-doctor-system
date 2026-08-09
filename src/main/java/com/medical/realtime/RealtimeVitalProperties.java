package com.medical.realtime;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 实时体征计算配置。
 *
 * <p>当前默认实现使用 Redis Sorted Set 保存滑动窗口状态，不依赖额外的消息中间件；
 * 后续接入 Flink 时可复用相同的窗口参数和输出契约。</p>
 */
@Data
@ConfigurationProperties(prefix = "realtime.vitals")
public class RealtimeVitalProperties {

    /** 是否启用实时体征计算 */
    private boolean enabled = true;

    /** 窗口大小（秒） */
    private long windowSeconds = 600;

    /** 窗口内至少需要出现多少次异常样本才触发连续异常预警 */
    private int minAbnormalSamples = 3;

    /** 同一老人、同一指标的连续异常预警冷却时间（秒） */
    private long warningCooldownSeconds = 1800;

    /** Redis 状态过期时间（秒），应略大于窗口大小 */
    private long stateTtlSeconds = 1800;
}

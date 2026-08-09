package com.medical.realtime;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** 实时计算模块配置入口。 */
@Configuration
@EnableConfigurationProperties(RealtimeVitalProperties.class)
public class RealtimeVitalConfiguration {
}

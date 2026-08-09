package com.medical.analytics;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ClickHouseAnalyticsProperties.class)
public class ClickHouseAnalyticsConfiguration {
}

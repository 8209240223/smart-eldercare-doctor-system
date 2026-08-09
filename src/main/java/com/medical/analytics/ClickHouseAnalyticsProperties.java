package com.medical.analytics;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "analytics.clickhouse")
public class ClickHouseAnalyticsProperties {
    private boolean enabled = false;
    private String baseUrl = "http://localhost:8123";
    private String database = "medical_analytics";
    private String username = "default";
    private String password = "";
    private int connectTimeoutMs = 3000;
    private int readTimeoutMs = 10000;
}

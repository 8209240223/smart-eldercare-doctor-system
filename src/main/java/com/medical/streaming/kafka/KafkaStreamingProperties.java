package com.medical.streaming.kafka;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "streaming.kafka")
public class KafkaStreamingProperties {
    private boolean enabled = false;
    private String bootstrapServers = "localhost:9092";
    private String vitalTopic = "medical.vitals";
    private String groupId = "medical-vital-persistence";
    private int concurrency = 1;
}

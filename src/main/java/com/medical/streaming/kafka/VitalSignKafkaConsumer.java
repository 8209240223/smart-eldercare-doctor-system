package com.medical.streaming.kafka;

import com.medical.mapper.VitalEventInboxMapper;
import com.medical.streaming.model.VitalSignEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Stage 2 consumer: records each event once in MySQL for replay, audit and idempotency. */
@Component
@ConditionalOnProperty(prefix = "streaming.kafka", name = "enabled", havingValue = "true")
public class VitalSignKafkaConsumer {
    private static final Logger log = LoggerFactory.getLogger(VitalSignKafkaConsumer.class);

    private final VitalEventInboxMapper vitalEventInboxMapper;

    public VitalSignKafkaConsumer(VitalEventInboxMapper vitalEventInboxMapper) {
        this.vitalEventInboxMapper = vitalEventInboxMapper;
    }

    @KafkaListener(topics = "${streaming.kafka.vital-topic:medical.vitals}",
            containerFactory = "vitalEventKafkaListenerContainerFactory")
    public void consume(VitalSignEvent event) {
        if (event == null || event.getEventId() == null || event.getElderId() == null) {
            throw new IllegalArgumentException("Invalid vital-sign event");
        }
        int inserted = vitalEventInboxMapper.insertIgnore(event);
        if (inserted == 1) {
            log.debug("Kafka vital event persisted: eventId={}, elderId={}", event.getEventId(), event.getElderId());
        }
    }
}

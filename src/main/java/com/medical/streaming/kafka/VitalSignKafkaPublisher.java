package com.medical.streaming.kafka;

import com.medical.streaming.event.VitalSignPersistedEvent;
import com.medical.streaming.model.VitalSignEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Publishes only after the MySQL business transaction has committed. */
@Component
@ConditionalOnBean(name = "vitalEventKafkaTemplate")
public class VitalSignKafkaPublisher {

    private final KafkaTemplate<String, VitalSignEvent> kafkaTemplate;
    private final KafkaStreamingProperties properties;

    public VitalSignKafkaPublisher(KafkaTemplate<String, VitalSignEvent> kafkaTemplate,
                                   KafkaStreamingProperties properties) {
        this.kafkaTemplate = kafkaTemplate;
        this.properties = properties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void publish(VitalSignPersistedEvent persistedEvent) {
        VitalSignEvent event = VitalSignEvent.from(persistedEvent.data(), persistedEvent.source());
        kafkaTemplate.send(properties.getVitalTopic(), String.valueOf(event.getElderId()), event);
    }
}

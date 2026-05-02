package com.threatintel.producer.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.threatintel.producer.model.IOCMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
@Slf4j
@RequiredArgsConstructor
public class IOCProducerService {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${kafka.topics.ioc-raw}")
    private String iocRawTopic;

    /**
     * Publish a single IOC to the ioc-raw Kafka topic.
     */
    public void publishIOC(IOCMessage ioc) {
        // Assign a unique message ID for deduplication tracking
        if (ioc.getMessageId() == null) {
            ioc.setMessageId(UUID.randomUUID().toString());
        }

        String key = ioc.getSource() + "_" + ioc.getValue();

        CompletableFuture<SendResult<String, Object>> future =
            kafkaTemplate.send(iocRawTopic, key, ioc);

        future.whenComplete((result, ex) -> {
            if (ex == null) {
                log.info("Published IOC to Kafka | topic={} | partition={} | offset={} | value={}",
                    iocRawTopic,
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset(),
                    ioc.getValue());
            } else {
                log.error("Failed to publish IOC to Kafka | value={} | error={}",
                    ioc.getValue(), ex.getMessage());
                // Could implement dead letter queue here
            }
        });
    }

    /**
     * Publish a batch of IOCs.
     */
    public int publishBatch(List<IOCMessage> iocs) {
        log.info("Publishing batch of {} IOCs to topic: {}", iocs.size(), iocRawTopic);
        int published = 0;

        for (IOCMessage ioc : iocs) {
            try {
                publishIOC(ioc);
                published++;
            } catch (Exception e) {
                log.error("Failed to publish IOC: {} | error: {}", ioc.getValue(), e.getMessage());
            }
        }

        log.info("Batch publish complete: {}/{} IOCs sent to Kafka", published, iocs.size());
        return published;
    }
}

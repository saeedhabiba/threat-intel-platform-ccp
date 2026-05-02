package com.threatintel.processing.service;

import com.threatintel.processing.model.IOCMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@Slf4j
@RequiredArgsConstructor
public class IOCConsumerService {

    private final RestTemplate restTemplate;

    @Value("${threat-intel.ranking-service-url}")
    private String rankingServiceUrl;

    // Simple deduplication cache (in production: use Redis)
    private final Set<String> processedIds = new HashSet<>();

    // IP validation pattern
    private static final Pattern IP_PATTERN = Pattern.compile(
        "^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}" +
        "(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$"
    );

    /**
     * Consume IOCs from Kafka topic 'ioc-raw'.
     * Manual acknowledgment for at-least-once delivery guarantee.
     */
    @KafkaListener(
        topics = "${kafka.topics.ioc-raw}",
        groupId = "processing-group",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void consumeIOC(ConsumerRecord<String, IOCMessage> record, Acknowledgment ack) {
        IOCMessage ioc = record.value();

        try {
            log.info("Consumed IOC from Kafka | partition={} | offset={} | value={}",
                record.partition(), record.offset(), ioc != null ? ioc.getValue() : "null");

            if (ioc == null) {
                log.warn("Received null IOC message, skipping");
                ack.acknowledge();
                return;
            }

            // Deduplication check
            String dedupKey = ioc.getSource() + "_" + ioc.getValue();
            if (processedIds.contains(dedupKey)) {
                log.debug("Duplicate IOC detected, skipping: {}", ioc.getValue());
                ack.acknowledge();
                return;
            }

            // Validate IOC
            if (!validateIOC(ioc)) {
                log.warn("IOC failed validation, discarding: {}", ioc.getValue());
                ack.acknowledge();
                return;
            }

            // Mark as processed
            processedIds.add(dedupKey);

            // Forward to ranking service
            forwardToRankingService(ioc);

            // Acknowledge offset commit
            ack.acknowledge();

        } catch (Exception e) {
            log.error("Error processing IOC: {} | error: {}",
                ioc != null ? ioc.getValue() : "null", e.getMessage());
            // Don't ack – will be retried by Kafka
        }
    }

    /**
     * Validate an IOC message.
     * Checks: non-null value, correct format, not empty.
     */
    private boolean validateIOC(IOCMessage ioc) {
        if (ioc.getValue() == null || ioc.getValue().isBlank()) {
            log.debug("Invalid IOC: empty value");
            return false;
        }
        if (ioc.getType() == null || ioc.getType() == IOCMessage.IOCType.UNKNOWN) {
            log.debug("Invalid IOC: unknown type for {}", ioc.getValue());
            return false;
        }
        if (ioc.getSource() == null || ioc.getSource().isBlank()) {
            log.debug("Invalid IOC: missing source");
            return false;
        }
        // Extra IP validation
        if (ioc.getType() == IOCMessage.IOCType.IP_ADDRESS) {
            if (!IP_PATTERN.matcher(ioc.getValue().trim()).matches()) {
                log.debug("Invalid IP format: {}", ioc.getValue());
                return false;
            }
        }
        return true;
    }

    /**
     * Forward validated IOC to ranking service via REST call.
     */
    private void forwardToRankingService(IOCMessage ioc) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<IOCMessage> request = new HttpEntity<>(ioc, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(
                rankingServiceUrl + "/api/rank",
                request,
                String.class
            );

            log.info("Forwarded IOC {} to ranking service. Response: {}",
                ioc.getValue(), response.getStatusCode());

        } catch (Exception e) {
            log.error("Failed to forward IOC {} to ranking service: {}",
                ioc.getValue(), e.getMessage());
        }
    }
}

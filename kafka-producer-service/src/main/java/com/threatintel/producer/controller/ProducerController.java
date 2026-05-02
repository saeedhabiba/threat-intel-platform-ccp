package com.threatintel.producer.controller;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.threatintel.producer.model.IOCMessage;
import com.threatintel.producer.service.IOCProducerService;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/produce")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class ProducerController {

    private final IOCProducerService producerService;

    /**
     * POST /api/produce
     * Accept list of IOCs and publish to Kafka.
     * Called by extraction-service.
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> produce(@RequestBody List<IOCMessage> iocs) {
        log.info("Received {} IOCs for Kafka publishing", iocs.size());

        if (iocs == null || iocs.isEmpty()) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", "No IOCs provided", "published", 0));
        }

        int published = producerService.publishBatch(iocs);

        return ResponseEntity.ok(Map.of(
            "message", "IOCs queued for Kafka",
            "received", iocs.size(),
            "published", published,
            "topic", "ioc-raw"
        ));
    }

    /**
     * GET /api/produce/health
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
            "service", "kafka-producer-service",
            "status", "UP",
            "port", "8083"
        ));
    }
}

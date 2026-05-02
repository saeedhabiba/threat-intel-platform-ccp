package com.threatintel.ranking.controller;

import com.threatintel.ranking.model.RankedIOC;
import com.threatintel.ranking.service.RankingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@RestController
@RequestMapping("/api/rank")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class RankingController {

    private final RankingService rankingService;

    /**
     * POST /api/rank
     * Accept an IOC, compute severity score, forward to database.
     */
    @PostMapping
    public ResponseEntity<RankedIOC> rankIOC(@RequestBody RankingService.IOCInput ioc) {
        log.info("Ranking request received for IOC: {}", ioc.getValue());
        RankedIOC ranked = rankingService.rankIOC(ioc);
        return ResponseEntity.ok(ranked);
    }

    /**
     * GET /api/rank/health
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
            "service", "ranking-service",
            "status", "UP",
            "port", "8085"
        ));
    }

    @Configuration
    static class RankingConfig {
        @Bean
        public RestTemplate restTemplate() {
            return new RestTemplate();
        }
    }
}

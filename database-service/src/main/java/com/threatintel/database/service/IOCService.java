package com.threatintel.database.service;

import com.threatintel.database.model.IOCEntity;
import com.threatintel.database.repository.IOCRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class IOCService {

    private final IOCRepository iocRepository;

    /**
     * Store or update an IOC (upsert by value+source).
     */
    @Transactional
    public IOCEntity storeIOC(IOCEntity incoming) {
        Optional<IOCEntity> existing = iocRepository.findByValueAndSource(
            incoming.getValue(), incoming.getSource());

        if (existing.isPresent()) {
            // Update existing record with latest scores
            IOCEntity entity = existing.get();
            entity.setSeverityScore(incoming.getSeverityScore());
            entity.setSeverity(incoming.getSeverity());
            entity.setRankingReason(incoming.getRankingReason());
            entity.setRankedAt(incoming.getRankedAt());
            entity.setDescription(incoming.getDescription());
            log.info("Updated existing IOC: {}", entity.getValue());
            return iocRepository.save(entity);
        } else {
            log.info("Storing new IOC: {}", incoming.getValue());
            return iocRepository.save(incoming);
        }
    }

    public List<IOCEntity> getAllIOCs() {
        return iocRepository.findAll();
    }

    public Optional<IOCEntity> getIOCById(Long id) {
        return iocRepository.findById(id);
    }

    public List<IOCEntity> getHighRiskIOCs() {
        return iocRepository.findHighRiskIOCs();
    }

    public List<IOCEntity> getIOCsBySeverity(String severity) {
        try {
            IOCEntity.Severity sev = IOCEntity.Severity.valueOf(severity.toUpperCase());
            return iocRepository.findBySeverityOrderBySeverityScoreDesc(sev);
        } catch (IllegalArgumentException e) {
            log.warn("Unknown severity level: {}", severity);
            return Collections.emptyList();
        }
    }

    public List<IOCEntity> searchIOCs(String query) {
        return iocRepository.searchByValue(query);
    }

    public List<IOCEntity> getRecentIOCs(int limit) {
        return iocRepository.findRecentIOCs(PageRequest.of(0, limit)).getContent();
    }

    /**
     * Analytics summary.
     */
    public Map<String, Object> getAnalytics() {
        Map<String, Object> analytics = new LinkedHashMap<>();

        long total = iocRepository.count();
        long critical = iocRepository.countBySeverity(IOCEntity.Severity.CRITICAL);
        long high = iocRepository.countBySeverity(IOCEntity.Severity.HIGH);
        long medium = iocRepository.countBySeverity(IOCEntity.Severity.MEDIUM);
        long low = iocRepository.countBySeverity(IOCEntity.Severity.LOW);
        long abuseCount = iocRepository.countBySource("ABUSEIPDB");
        long alienCount = iocRepository.countBySource("ALIENVAULT");
        Double avgScore = iocRepository.findAverageSeverityScore();

        analytics.put("totalIOCs", total);
        analytics.put("criticalCount", critical);
        analytics.put("highCount", high);
        analytics.put("mediumCount", medium);
        analytics.put("lowCount", low);
        analytics.put("highRiskCount", critical + high);  // For frontend
        analytics.put("abuseipdbCount", abuseCount);
        analytics.put("alienvaultCount", alienCount);
        analytics.put("averageSeverityScore", avgScore != null ? Math.round(avgScore) : 0);
        analytics.put("generatedAt", LocalDateTime.now());

        return analytics;
    }
}

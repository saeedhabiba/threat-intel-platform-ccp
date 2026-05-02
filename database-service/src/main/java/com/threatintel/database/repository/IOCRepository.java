package com.threatintel.database.repository;

import com.threatintel.database.model.IOCEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IOCRepository extends JpaRepository<IOCEntity, Long> {

    // Find by value and source (unique constraint)
    Optional<IOCEntity> findByValueAndSource(String value, String source);

    // Find by severity level
    List<IOCEntity> findBySeverityOrderBySeverityScoreDesc(IOCEntity.Severity severity);

    // Find HIGH and CRITICAL severity
    @Query("SELECT i FROM IOCEntity i WHERE i.severity IN ('HIGH', 'CRITICAL') ORDER BY i.severityScore DESC")
    List<IOCEntity> findHighRiskIOCs();

    // Search by value (partial match)
    @Query("SELECT i FROM IOCEntity i WHERE LOWER(i.value) LIKE LOWER(CONCAT('%', :query, '%'))")
    List<IOCEntity> searchByValue(@Param("query") String query);

    // Find by source
    List<IOCEntity> findBySourceOrderByCreatedAtDesc(String source);

    // Find by type
    List<IOCEntity> findByTypeOrderBySeverityScoreDesc(IOCEntity.IOCType type);

    // Count by severity
    long countBySeverity(IOCEntity.Severity severity);

    // Count by source
    long countBySource(String source);

    // Analytics: average severity score
    @Query("SELECT AVG(i.severityScore) FROM IOCEntity i")
    Double findAverageSeverityScore();

    // Top N by score
    @Query("SELECT i FROM IOCEntity i ORDER BY i.severityScore DESC")
    Page<IOCEntity> findTopByScore(Pageable pageable);

    // Recent IOCs (last N)
    @Query("SELECT i FROM IOCEntity i ORDER BY i.createdAt DESC")
    Page<IOCEntity> findRecentIOCs(Pageable pageable);
}

package com.ratana.task_management_api.performance.repository;

import com.ratana.task_management_api.performance.entity.PerformanceAward;
import com.ratana.task_management_api.performance.enums.PerformancePeriod;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PerformanceAwardRepository extends JpaRepository<PerformanceAward, UUID> {

    boolean existsByDepartmentIdAndPeriodAndPeriodYearAndPeriodNumber(
            UUID departmentId, PerformancePeriod period, Integer periodYear, Integer periodNumber);

    @EntityGraph(attributePaths = "entries")
    @Query("SELECT a FROM PerformanceAward a WHERE a.id = :id")
    Optional<PerformanceAward> findWithEntriesById(@Param("id") UUID id);

    /** The given awards with their entries. */
    @EntityGraph(attributePaths = "entries")
    @Query("SELECT DISTINCT a FROM PerformanceAward a WHERE a.id IN :ids")
    List<PerformanceAward> findWithEntriesByIdIn(@Param("ids") Collection<UUID> ids);

    /** The departments' awards published since {@code since}, newest first, with their entries. */
    @EntityGraph(attributePaths = "entries")
    @Query("SELECT DISTINCT a FROM PerformanceAward a WHERE a.departmentId IN :departmentIds AND a.publishedAt >= :since"
            + " ORDER BY a.publishedAt DESC")
    List<PerformanceAward> findRecent(@Param("departmentIds") Collection<UUID> departmentIds, @Param("since") Instant since);

    /** The departments' awards published since {@code since} that the user hasn't closed yet, newest first. */
    @Query("SELECT a FROM PerformanceAward a WHERE a.departmentId IN :departmentIds AND a.publishedAt >= :since"
            + " AND NOT EXISTS (SELECT v.id FROM PerformanceAwardView v WHERE v.awardId = a.id AND v.userId = :userId)"
            + " ORDER BY a.publishedAt DESC")
    List<PerformanceAward> findPending(@Param("departmentIds") Collection<UUID> departmentIds, @Param("userId") UUID userId,
                                       @Param("since") Instant since, Pageable pageable);
}

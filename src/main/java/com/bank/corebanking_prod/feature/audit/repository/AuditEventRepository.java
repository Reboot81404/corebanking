package com.bank.corebanking_prod.feature.audit.repository;

import com.bank.corebanking_prod.feature.audit.model.entity.AuditEventEntity;
import com.bank.corebanking_prod.feature.audit.model.enums.AuditOutcome;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;

@Repository
public interface AuditEventRepository extends JpaRepository<AuditEventEntity, Long> {

    @Query("SELECT a FROM AuditEventEntity a " +
           "WHERE (:eventType IS NULL OR a.eventType = :eventType) " +
           "AND (:outcome IS NULL OR a.outcome = :outcome) " +
           "AND (:actorId IS NULL OR a.actorId = :actorId) " +
           "AND (:resourceReference IS NULL OR a.resourceReference = :resourceReference) " +
           "AND (:from IS NULL OR a.eventTimestamp >= :from) " +
           "AND (:to IS NULL OR a.eventTimestamp < :to) " +
           "ORDER BY a.eventTimestamp DESC, a.id DESC")
    Page<AuditEventEntity> searchAuditEvents(
            @Param("eventType") String eventType,
            @Param("outcome") AuditOutcome outcome,
            @Param("actorId") Long actorId,
            @Param("resourceReference") String resourceReference,
            @Param("from") Instant from,
            @Param("to") Instant to,
            Pageable pageable);
}

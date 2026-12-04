package com.bank.corebanking_prod.feature.audit.service;

import com.bank.corebanking_prod.feature.audit.model.dto.AuditEventDto;
import com.bank.corebanking_prod.feature.audit.model.enums.AuditOutcome;
import org.springframework.data.domain.Page;

import java.time.Instant;

public interface AuditService {

    void recordInCurrentTransaction(
            String eventType,
            AuditOutcome outcome,
            Long actorId,
            String actorUsername,
            String resourceType,
            String resourceReference,
            String details);

    void recordInNewTransaction(
            String eventType,
            AuditOutcome outcome,
            Long actorId,
            String actorUsername,
            String resourceType,
            String resourceReference,
            String details);

    Page<AuditEventDto.Response> searchAuditEvents(
            String eventType,
            AuditOutcome outcome,
            Long actorId,
            String resourceReference,
            Instant from,
            Instant to,
            int page,
            int size);
}

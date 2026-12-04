package com.bank.corebanking_prod.feature.audit.service;

import com.bank.corebanking_prod.feature.audit.model.dto.AuditEventDto;
import com.bank.corebanking_prod.feature.audit.model.entity.AuditEventEntity;
import com.bank.corebanking_prod.feature.audit.model.enums.AuditOutcome;
import com.bank.corebanking_prod.feature.audit.repository.AuditEventRepository;
import com.bank.corebanking_prod.feature.auth.security.AuthenticatedUser;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuditServiceImpl implements AuditService {

    public static final String CORRELATION_ID_MDC_KEY = "correlationId";
    private static final int MAX_PAGE_SIZE = 100;

    private final AuditEventRepository auditEventRepository;

    public AuditServiceImpl(AuditEventRepository auditEventRepository) {
        this.auditEventRepository = auditEventRepository;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordInCurrentTransaction(
            String eventType,
            AuditOutcome outcome,
            Long actorId,
            String actorUsername,
            String resourceType,
            String resourceReference,
            String details) {
        saveAuditEvent(eventType, outcome, actorId, actorUsername, resourceType, resourceReference, details);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordInNewTransaction(
            String eventType,
            AuditOutcome outcome,
            Long actorId,
            String actorUsername,
            String resourceType,
            String resourceReference,
            String details) {
        saveAuditEvent(eventType, outcome, actorId, actorUsername, resourceType, resourceReference, details);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AuditEventDto.Response> searchAuditEvents(
            String eventType,
            AuditOutcome outcome,
            Long actorId,
            String resourceReference,
            Instant from,
            Instant to,
            int page,
            int size) {

        if (page < 0) {
            throw new IllegalArgumentException("Page index must not be negative.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        if (from != null && to != null && !from.isBefore(to)) {
            throw new IllegalArgumentException("'from' timestamp must be strictly before 'to' timestamp.");
        }

        recordAuditQueryAccess();

        return auditEventRepository.searchAuditEvents(
                        eventType,
                        outcome,
                        actorId,
                        resourceReference,
                        from,
                        to,
                        PageRequest.of(page, size)
                )
                .map(this::mapToResponse);
    }

    private void saveAuditEvent(
            String eventType,
            AuditOutcome outcome,
            Long actorId,
            String actorUsername,
            String resourceType,
            String resourceReference,
            String details) {
        String correlationId = resolveCorrelationId();
        AuditEventEntity entity = new AuditEventEntity(
                eventType,
                outcome,
                actorId,
                actorUsername,
                resourceType,
                resourceReference,
                correlationId,
                truncateDetails(details)
        );
        auditEventRepository.save(entity);
    }

    private void recordAuditQueryAccess() {
        Long currentActorId = null;
        String currentUsername = null;
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            currentActorId = user.getId();
            currentUsername = user.getUsername();
        }
        saveAuditEvent(
                "AUDIT_TRAIL_QUERIED",
                AuditOutcome.SUCCESS,
                currentActorId,
                currentUsername,
                "AUDIT_EVENT",
                "SEARCH",
                "Authorized audit trail search executed"
        );
    }

    private String resolveCorrelationId() {
        String correlationId = MDC.get(CORRELATION_ID_MDC_KEY);
        return (correlationId != null && !correlationId.isBlank())
                ? correlationId
                : UUID.randomUUID().toString();
    }

    private String truncateDetails(String details) {
        if (details == null) {
            return null;
        }
        return details.length() <= 500 ? details : details.substring(0, 500);
    }

    private AuditEventDto.Response mapToResponse(AuditEventEntity entity) {
        return new AuditEventDto.Response(
                entity.getEventId(),
                entity.getEventType(),
                entity.getEventTimestamp(),
                entity.getOutcome(),
                entity.getActorId(),
                entity.getActorUsername(),
                entity.getResourceType(),
                entity.getResourceReference(),
                entity.getCorrelationId(),
                entity.getDetails()
        );
    }
}

package com.bank.corebanking_prod.feature.audit.listener;

import com.bank.corebanking_prod.feature.audit.model.enums.AuditOutcome;
import com.bank.corebanking_prod.feature.audit.service.AuditService;
import com.bank.corebanking_prod.feature.auth.event.AuthenticationAuditEvent;
import com.bank.corebanking_prod.feature.auth.event.AuthorizationAuditEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class SecurityAuditEventListener {

    private final AuditService auditService;

    public SecurityAuditEventListener(AuditService auditService) {
        this.auditService = auditService;
    }

    @EventListener
    public void onAuthenticationAuditEvent(AuthenticationAuditEvent event) {
        AuditOutcome outcome = event.outcome() == AuthenticationAuditEvent.Outcome.SUCCESS
                ? AuditOutcome.SUCCESS
                : AuditOutcome.FAILURE;

        String targetRef = event.targetIdentityId() != null
                ? String.valueOf(event.targetIdentityId())
                : null;

        auditService.recordInNewTransaction(
                event.action(),
                outcome,
                event.actorIdentityId(),
                null,
                "USER_IDENTITY",
                targetRef,
                "Authentication event: " + event.action()
        );
    }

    @EventListener
    public void onAuthorizationAuditEvent(AuthorizationAuditEvent event) {
        AuditOutcome outcome = event.decision() == AuthorizationAuditEvent.Decision.ALLOWED
                ? AuditOutcome.SUCCESS
                : AuditOutcome.DENIED;

        String resourceRef = event.resourceId() != null
                ? String.valueOf(event.resourceId())
                : null;

        auditService.recordInNewTransaction(
                event.action(),
                outcome,
                event.actorIdentityId(),
                null,
                event.resourceType(),
                resourceRef,
                "Authorization decision: " + event.decision()
        );
    }
}

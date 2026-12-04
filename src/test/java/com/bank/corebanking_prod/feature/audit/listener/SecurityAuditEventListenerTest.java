package com.bank.corebanking_prod.feature.audit.listener;

import com.bank.corebanking_prod.feature.audit.model.enums.AuditOutcome;
import com.bank.corebanking_prod.feature.audit.service.AuditService;
import com.bank.corebanking_prod.feature.auth.event.AuthenticationAuditEvent;
import com.bank.corebanking_prod.feature.auth.event.AuthorizationAuditEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SecurityAuditEventListenerTest {

    @Mock
    private AuditService auditService;

    @InjectMocks
    private SecurityAuditEventListener listener;

    @Test
    @DisplayName("Başarılı login olayı AuditOutcome.SUCCESS ile yeni transaction'da kaydedilmeli")
    void shouldRecordSuccessOnAuthenticationSuccess() {
        AuthenticationAuditEvent event = new AuthenticationAuditEvent(
                Instant.now(),
                AuthenticationAuditEvent.Outcome.SUCCESS,
                10L,
                10L,
                "LOGIN_SUCCESS"
        );

        listener.onAuthenticationAuditEvent(event);

        ArgumentCaptor<String> detailsCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditService).recordInNewTransaction(
                eq("LOGIN_SUCCESS"),
                eq(AuditOutcome.SUCCESS),
                eq(10L),
                isNull(),
                eq("USER_IDENTITY"),
                eq("10"),
                detailsCaptor.capture()
        );
        assertFalse(detailsCaptor.getValue().contains("password"));
        assertFalse(detailsCaptor.getValue().contains("Bearer"));
    }

    @Test
    @DisplayName("Başarısız login olayı AuditOutcome.FAILURE ile kaydedilmeli")
    void shouldRecordFailureOnAuthenticationFailure() {
        AuthenticationAuditEvent event = new AuthenticationAuditEvent(
                Instant.now(),
                AuthenticationAuditEvent.Outcome.FAILURE,
                null,
                null,
                "LOGIN_FAILED"
        );

        listener.onAuthenticationAuditEvent(event);

        verify(auditService).recordInNewTransaction(
                eq("LOGIN_FAILED"),
                eq(AuditOutcome.FAILURE),
                isNull(),
                isNull(),
                eq("USER_IDENTITY"),
                isNull(),
                eq("Authentication event: LOGIN_FAILED")
        );
    }

    @Test
    @DisplayName("Yetkili erişim kararı AuditOutcome.SUCCESS ile kaydedilmeli")
    void shouldRecordSuccessOnAuthorizationAllowed() {
        AuthorizationAuditEvent event = new AuthorizationAuditEvent(
                Instant.now(),
                5L,
                AuthorizationAuditEvent.Decision.ALLOWED,
                "READ_ACCOUNT",
                "ACCOUNT",
                100L
        );

        listener.onAuthorizationAuditEvent(event);

        verify(auditService).recordInNewTransaction(
                eq("READ_ACCOUNT"),
                eq(AuditOutcome.SUCCESS),
                eq(5L),
                isNull(),
                eq("ACCOUNT"),
                eq("100"),
                eq("Authorization decision: ALLOWED")
        );
    }

    @Test
    @DisplayName("Yetkisiz erişim kararı AuditOutcome.DENIED ile kaydedilmeli")
    void shouldRecordDeniedOnAuthorizationDenied() {
        AuthorizationAuditEvent event = new AuthorizationAuditEvent(
                Instant.now(),
                5L,
                AuthorizationAuditEvent.Decision.DENIED,
                "READ_ACCOUNT",
                "ACCOUNT",
                100L
        );

        listener.onAuthorizationAuditEvent(event);

        verify(auditService).recordInNewTransaction(
                eq("READ_ACCOUNT"),
                eq(AuditOutcome.DENIED),
                eq(5L),
                isNull(),
                eq("ACCOUNT"),
                eq("100"),
                eq("Authorization decision: DENIED")
        );
    }
}

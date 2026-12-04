package com.bank.corebanking_prod.feature.audit.service;

import com.bank.corebanking_prod.feature.audit.model.dto.AuditEventDto;
import com.bank.corebanking_prod.feature.audit.model.entity.AuditEventEntity;
import com.bank.corebanking_prod.feature.audit.model.enums.AuditOutcome;
import com.bank.corebanking_prod.feature.audit.repository.AuditEventRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    private AuditEventRepository auditEventRepository;

    @InjectMocks
    private AuditServiceImpl auditService;

    @Test
    @DisplayName("recordInCurrentTransaction MDC'deki correlationId ile audit kaydı oluşturmalı")
    void shouldRecordAuditEventWithMdcCorrelationId() {
        MDC.put(AuditServiceImpl.CORRELATION_ID_MDC_KEY, "corr-12345");
        try {
            auditService.recordInCurrentTransaction(
                    "INTERNAL_TRANSFER",
                    AuditOutcome.SUCCESS,
                    42L,
                    "operator",
                    "ACCOUNT",
                    "100",
                    "Transfer completed"
            );

            ArgumentCaptor<AuditEventEntity> captor = ArgumentCaptor.forClass(AuditEventEntity.class);
            verify(auditEventRepository).save(captor.capture());

            AuditEventEntity saved = captor.getValue();
            assertEquals("INTERNAL_TRANSFER", saved.getEventType());
            assertEquals(AuditOutcome.SUCCESS, saved.getOutcome());
            assertEquals(42L, saved.getActorId());
            assertEquals("corr-12345", saved.getCorrelationId());
            assertNotNull(saved.getEventId());
            assertNotNull(saved.getEventTimestamp());
        } finally {
            MDC.clear();
        }
    }

    @Test
    @DisplayName("searchAuditEvents sorgu çalıştırdığında kendi erişimini de audit kaydına yazmalı")
    void shouldAuditTrailSearchQueries() {
        AuditEventEntity entity = new AuditEventEntity(
                "LOGIN_FAILED", AuditOutcome.FAILURE, null, "unknown", "AUTH", "LOGIN", "corr-1", "Bad credentials"
        );
        when(auditEventRepository.searchAuditEvents(any(), any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entity)));

        Page<AuditEventDto.Response> result = auditService.searchAuditEvents(
                null, null, null, null, null, null, 0, 20
        );

        assertEquals(1, result.getTotalElements());
        verify(auditEventRepository, times(1)).save(any(AuditEventEntity.class));
    }

    @Test
    @DisplayName("Geçersiz sayfa boyutu verildiğinde IllegalArgumentException fırlatılmalı")
    void shouldRejectInvalidPageSize() {
        assertThrows(IllegalArgumentException.class, () ->
                auditService.searchAuditEvents(null, null, null, null, null, null, 0, 101));
    }
}

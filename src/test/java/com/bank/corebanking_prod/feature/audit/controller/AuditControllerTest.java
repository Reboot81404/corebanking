package com.bank.corebanking_prod.feature.audit.controller;

import com.bank.corebanking_prod.feature.audit.model.dto.AuditEventDto;
import com.bank.corebanking_prod.feature.audit.model.enums.AuditOutcome;
import com.bank.corebanking_prod.feature.audit.service.AuditService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuditController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuditControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuditService auditService;

    @Test
    @DisplayName("GET /api/v1/audit-events HTTP 200 ve sayfalı audit olaylarını dönmeli")
    void shouldReturnPagedAuditEvents() throws Exception {
        AuditEventDto.Response item = new AuditEventDto.Response(
                "evt-1",
                "INTERNAL_TRANSFER",
                Instant.now(),
                AuditOutcome.SUCCESS,
                42L,
                "operator",
                "ACCOUNT",
                "100",
                "corr-1",
                "Transfer completed"
        );
        when(auditService.searchAuditEvents(any(), any(), any(), any(), any(), any(), eq(0), eq(20)))
                .thenReturn(new PageImpl<>(List.of(item)));

        mockMvc.perform(get("/api/v1/audit-events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].eventId").value("evt-1"))
                .andExpect(jsonPath("$.content[0].eventType").value("INTERNAL_TRANSFER"))
                .andExpect(jsonPath("$.content[0].outcome").value("SUCCESS"));
    }
}

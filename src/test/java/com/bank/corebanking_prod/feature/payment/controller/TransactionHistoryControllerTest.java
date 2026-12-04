package com.bank.corebanking_prod.feature.payment.controller;

import com.bank.corebanking_prod.feature.payment.model.dto.TransactionHistoryDto;
import com.bank.corebanking_prod.feature.payment.service.TransactionHistoryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransactionHistoryController.class)
@AutoConfigureMockMvc(addFilters = false)
class TransactionHistoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransactionHistoryService transactionHistoryService;

    @Test
    @DisplayName("GET /api/v1/accounts/{accountId}/transactions HTTP 200 ve sayfalı işlem listesi dönmeli")
    void shouldReturnPagedTransactions() throws Exception {
        TransactionHistoryDto.TransactionItemResponse item = new TransactionHistoryDto.TransactionItemResponse(
                10L,
                "INTERNAL_TRANSFER",
                "DEBIT",
                new BigDecimal("150.00"),
                "TRY",
                LocalDateTime.now(),
                "TR90******************0002"
        );
        when(transactionHistoryService.getAccountTransactions(eq(1L), eq(TransactionHistoryDto.TransactionDirection.ALL), isNull(), isNull(), eq(0), eq(20)))
                .thenReturn(new PageImpl<>(List.of(item)));

        mockMvc.perform(get("/api/v1/accounts/1/transactions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].transactionId").value(10))
                .andExpect(jsonPath("$.content[0].direction").value("DEBIT"))
                .andExpect(jsonPath("$.content[0].counterpartyIban").value("TR90******************0002"));
    }

    @Test
    @DisplayName("Geçersiz sayfa boyutu veya tarih aralığında HTTP 400 Bad Request dönmeli")
    void shouldReturnBadRequestWhenValidationFails() throws Exception {
        when(transactionHistoryService.getAccountTransactions(eq(1L), any(), any(), any(), eq(0), eq(200)))
                .thenThrow(new IllegalArgumentException("Page size must be between 1 and 100."));

        mockMvc.perform(get("/api/v1/accounts/1/transactions")
                        .param("size", "200"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Page size must be between 1 and 100."));
    }
}

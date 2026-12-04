package com.bank.corebanking_prod.feature.payment.service;

import com.bank.corebanking_prod.feature.account.model.dto.AccountDto;
import com.bank.corebanking_prod.feature.account.model.enums.Currency;
import com.bank.corebanking_prod.feature.account.service.AccountService;
import com.bank.corebanking_prod.feature.payment.model.dto.TransactionHistoryDto;
import com.bank.corebanking_prod.feature.payment.model.entity.TransactionHistoryEntity;
import com.bank.corebanking_prod.feature.payment.repository.TransactionHistoryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionHistoryServiceTest {

    @Mock
    private AccountService accountService;

    @Mock
    private TransactionHistoryRepository transactionHistoryRepository;

    @InjectMocks
    private TransactionHistoryService transactionHistoryService;

    private static final String ACCOUNT_IBAN = "TR200000000000000000000001";
    private static final String OTHER_IBAN = "TR900000000000000000000002";

    @Test
    @DisplayName("ALL yönünde hem gelen hem giden işlemler yönü ve maskeli IBAN ile dönmeli")
    void shouldReturnDebitAndCreditWithMaskedCounterparty() {
        when(accountService.getAccountById(1L)).thenReturn(
                new AccountDto.Response(1L, ACCOUNT_IBAN, new BigDecimal("500.00"), Currency.TRY, 10L, LocalDateTime.now())
        );

        TransactionHistoryEntity outgoing = new TransactionHistoryEntity(ACCOUNT_IBAN, OTHER_IBAN, new BigDecimal("100.00"), Currency.TRY);
        outgoing.setId(11L);
        outgoing.setTimestamp(LocalDateTime.now());

        TransactionHistoryEntity incoming = new TransactionHistoryEntity(OTHER_IBAN, ACCOUNT_IBAN, new BigDecimal("250.00"), Currency.TRY);
        incoming.setId(12L);
        incoming.setTimestamp(LocalDateTime.now().minusMinutes(5));

        when(transactionHistoryRepository.findAccountTransactions(eq(ACCOUNT_IBAN), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(outgoing, incoming)));

        Page<TransactionHistoryDto.TransactionItemResponse> result =
                transactionHistoryService.getAccountTransactions(1L, TransactionHistoryDto.TransactionDirection.ALL, null, null, 0, 20);

        assertEquals(2, result.getTotalElements());
        assertEquals("DEBIT", result.getContent().get(0).getDirection());
        assertEquals("TR90******************0002", result.getContent().get(0).getCounterpartyIban());
        assertEquals("CREDIT", result.getContent().get(1).getDirection());
    }

    @Test
    @DisplayName("DEBIT yönü seçildiğinde sadece giden işlemler sorgulanmalı")
    void shouldQueryOnlyDebitsWhenDirectionIsDebit() {
        when(accountService.getAccountById(1L)).thenReturn(
                new AccountDto.Response(1L, ACCOUNT_IBAN, new BigDecimal("500.00"), Currency.TRY, 10L, LocalDateTime.now())
        );
        when(transactionHistoryRepository.findAccountDebits(eq(ACCOUNT_IBAN), any(), any(), any(Pageable.class)))
                .thenReturn(Page.empty());

        transactionHistoryService.getAccountTransactions(1L, TransactionHistoryDto.TransactionDirection.DEBIT, null, null, 0, 10);

        verify(transactionHistoryRepository).findAccountDebits(eq(ACCOUNT_IBAN), isNull(), isNull(), any(Pageable.class));
        verify(transactionHistoryRepository, never()).findAccountTransactions(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Sayfa boyutu 100'den büyük veya negatif sayfa verildiğinde IllegalArgumentException fırlatılmalı")
    void shouldRejectInvalidPaginationAndDateRange() {
        assertThrows(IllegalArgumentException.class, () ->
                transactionHistoryService.getAccountTransactions(1L, TransactionHistoryDto.TransactionDirection.ALL, null, null, -1, 20));

        assertThrows(IllegalArgumentException.class, () ->
                transactionHistoryService.getAccountTransactions(1L, TransactionHistoryDto.TransactionDirection.ALL, null, null, 0, 101));

        LocalDateTime now = LocalDateTime.now();
        assertThrows(IllegalArgumentException.class, () ->
                transactionHistoryService.getAccountTransactions(1L, TransactionHistoryDto.TransactionDirection.ALL, now, now.minusHours(1), 0, 20));
    }
}

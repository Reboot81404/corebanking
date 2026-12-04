package com.bank.corebanking_prod.feature.ledger.service;

import com.bank.corebanking_prod.feature.account.model.dto.AccountDto;
import com.bank.corebanking_prod.feature.account.model.enums.Currency;
import com.bank.corebanking_prod.feature.account.service.AccountService;
import com.bank.corebanking_prod.feature.ledger.model.dto.ReconciliationReportDto;
import com.bank.corebanking_prod.feature.ledger.model.entity.LedgerAccountEntity;
import com.bank.corebanking_prod.feature.ledger.model.enums.LedgerAccountType;
import com.bank.corebanking_prod.feature.ledger.model.enums.NormalBalance;
import com.bank.corebanking_prod.feature.ledger.repository.JournalEntryLineRepository;
import com.bank.corebanking_prod.feature.ledger.repository.LedgerAccountRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LedgerReconciliationServiceTest {

    @Mock
    private AccountService accountService;

    @Mock
    private LedgerAccountRepository ledgerAccountRepository;

    @Mock
    private JournalEntryLineRepository journalEntryLineRepository;

    @InjectMocks
    private LedgerReconciliationServiceImpl reconciliationService;

    private JournalEntryLineRepository.LedgerBalanceProjection projection(
            Long ledgerAccountId, BigDecimal debit, BigDecimal credit) {
        return new JournalEntryLineRepository.LedgerBalanceProjection() {
            @Override
            public Long getLedgerAccountId() {
                return ledgerAccountId;
            }

            @Override
            public BigDecimal getTotalDebit() {
                return debit;
            }

            @Override
            public BigDecimal getTotalCredit() {
                return credit;
            }
        };
    }

    @Test
    @DisplayName("Tüm hesaplar mutabık olduğunda discrepancyCount = 0 dönmeli")
    void shouldReportZeroDiscrepancyWhenFullyReconciled() {
        AccountDto.Response acc = new AccountDto.Response(
                1L, "TR200000000000000000000001", new BigDecimal("500.00"), Currency.TRY, 10L, LocalDateTime.now()
        );
        when(accountService.getAccountsPage(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(acc)));

        LedgerAccountEntity la = new LedgerAccountEntity(
                "DEP-TR200000000000000000000001", "Deposit", LedgerAccountType.CUSTOMER_DEPOSIT, NormalBalance.CREDIT, Currency.TRY, 1L
        );
        la.setId(10L);
        when(ledgerAccountRepository.findByBankAccountIdIn(List.of(1L))).thenReturn(List.of(la));

        when(journalEntryLineRepository.sumTotalsByLedgerAccountIds(List.of(10L)))
                .thenReturn(List.of(projection(10L, new BigDecimal("100.00"), new BigDecimal("600.00"))));
        when(journalEntryLineRepository.findUnbalancedPostedJournalEntryIds(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        ReconciliationReportDto report = reconciliationService.reconcileCustomerDeposits();

        assertTrue(report.isFullyReconciled());
        assertEquals(1, report.getTotalAccountsChecked());
        assertEquals(1, report.getMatchedAccounts());
        assertEquals(0, report.getDiscrepancyCount());
        assertTrue(report.getMissingLedgerAccountBankIds().isEmpty());
        assertTrue(report.getUnbalancedJournalEntryIds().isEmpty());
    }

    @Test
    @DisplayName("Bakiye uyumsuzluğu olduğunda discrepancy raporlanmalı")
    void shouldReportDiscrepancyWhenBalanceDiffers() {
        AccountDto.Response acc = new AccountDto.Response(
                1L, "TR200000000000000000000001", new BigDecimal("500.00"), Currency.TRY, 10L, LocalDateTime.now()
        );
        when(accountService.getAccountsPage(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(acc)));

        LedgerAccountEntity la = new LedgerAccountEntity(
                "DEP-TR200000000000000000000001", "Deposit", LedgerAccountType.CUSTOMER_DEPOSIT, NormalBalance.CREDIT, Currency.TRY, 1L
        );
        la.setId(10L);
        when(ledgerAccountRepository.findByBankAccountIdIn(List.of(1L))).thenReturn(List.of(la));

        when(journalEntryLineRepository.sumTotalsByLedgerAccountIds(List.of(10L)))
                .thenReturn(List.of(projection(10L, BigDecimal.ZERO, new BigDecimal("450.00"))));
        when(journalEntryLineRepository.findUnbalancedPostedJournalEntryIds(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        ReconciliationReportDto report = reconciliationService.reconcileCustomerDeposits();

        assertFalse(report.isFullyReconciled());
        assertEquals(1, report.getDiscrepancyCount());
        assertEquals(0, new BigDecimal("50.00").compareTo(report.getDiscrepancies().get(0).getDifference()));
    }

    @Test
    @DisplayName("Ledger hesabı eksik olduğunda missingLedgerAccountBankIds listesine eklenmeli")
    void shouldReportMissingLedgerAccount() {
        AccountDto.Response acc = new AccountDto.Response(
                2L, "TR900000000000000000000002", new BigDecimal("100.00"), Currency.TRY, 10L, LocalDateTime.now()
        );
        when(accountService.getAccountsPage(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(acc)));
        when(ledgerAccountRepository.findByBankAccountIdIn(List.of(2L))).thenReturn(List.of());
        when(journalEntryLineRepository.findUnbalancedPostedJournalEntryIds(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        ReconciliationReportDto report = reconciliationService.reconcileCustomerDeposits();

        assertFalse(report.isFullyReconciled());
        assertEquals(List.of(2L), report.getMissingLedgerAccountBankIds());
    }

    @Test
    @DisplayName("Dengesiz POSTED journal entry bulunduğunda raporlanmalı")
    void shouldReportUnbalancedPostedJournalEntries() {
        when(accountService.getAccountsPage(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
        when(journalEntryLineRepository.findUnbalancedPostedJournalEntryIds(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(99L)));

        ReconciliationReportDto report = reconciliationService.reconcileCustomerDeposits();

        assertFalse(report.isFullyReconciled());
        assertEquals(List.of(99L), report.getUnbalancedJournalEntryIds());
    }
}

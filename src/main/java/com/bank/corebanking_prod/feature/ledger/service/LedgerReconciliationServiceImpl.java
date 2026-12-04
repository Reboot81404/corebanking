package com.bank.corebanking_prod.feature.ledger.service;

import com.bank.corebanking_prod.feature.account.model.dto.AccountDto;
import com.bank.corebanking_prod.feature.account.service.AccountService;
import com.bank.corebanking_prod.feature.ledger.domain.LedgerDomainValidator;
import com.bank.corebanking_prod.feature.ledger.model.dto.ReconciliationReportDto;
import com.bank.corebanking_prod.feature.ledger.model.entity.LedgerAccountEntity;
import com.bank.corebanking_prod.feature.ledger.repository.JournalEntryLineRepository;
import com.bank.corebanking_prod.feature.ledger.repository.LedgerAccountRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class LedgerReconciliationServiceImpl implements LedgerReconciliationService {

    private static final int RECONCILIATION_BATCH_SIZE = 500;
    private static final int MAX_REPORT_DETAILS = 100;

    private final AccountService accountService;
    private final LedgerAccountRepository ledgerAccountRepository;
    private final JournalEntryLineRepository journalEntryLineRepository;

    public LedgerReconciliationServiceImpl(
            AccountService accountService,
            LedgerAccountRepository ledgerAccountRepository,
            JournalEntryLineRepository journalEntryLineRepository) {
        this.accountService = accountService;
        this.ledgerAccountRepository = ledgerAccountRepository;
        this.journalEntryLineRepository = journalEntryLineRepository;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReconciliationReportDto reconcileCustomerDeposits() {
        int totalAccountsChecked = 0;
        int matchedAccounts = 0;
        int discrepancyCount = 0;
        boolean detailsTruncated = false;
        List<ReconciliationReportDto.DiscrepancyItem> discrepancies = new ArrayList<>();
        List<Long> missingLedgerAccounts = new ArrayList<>();

        int pageNumber = 0;
        Page<AccountDto.Response> accountPage;

        do {
            accountPage = accountService.getAccountsPage(
                    PageRequest.of(pageNumber, RECONCILIATION_BATCH_SIZE, Sort.by("id").ascending())
            );
            List<AccountDto.Response> accounts = accountPage.getContent();
            if (accounts.isEmpty()) {
                break;
            }

            totalAccountsChecked += accounts.size();

            List<Long> bankAccountIds = accounts.stream()
                    .map(AccountDto.Response::getId)
                    .toList();

            Map<Long, LedgerAccountEntity> ledgerByBankAccountId = ledgerAccountRepository
                    .findByBankAccountIdIn(bankAccountIds)
                    .stream()
                    .collect(Collectors.toMap(LedgerAccountEntity::getBankAccountId, Function.identity()));

            List<Long> ledgerAccountIds = ledgerByBankAccountId.values().stream()
                    .map(LedgerAccountEntity::getId)
                    .toList();

            Map<Long, JournalEntryLineRepository.LedgerBalanceProjection> totalsByLedgerId =
                    ledgerAccountIds.isEmpty()
                            ? Map.of()
                            : journalEntryLineRepository.sumTotalsByLedgerAccountIds(ledgerAccountIds)
                                    .stream()
                                    .collect(Collectors.toMap(
                                            JournalEntryLineRepository.LedgerBalanceProjection::getLedgerAccountId,
                                            Function.identity()
                                    ));

            for (AccountDto.Response account : accounts) {
                LedgerAccountEntity la = ledgerByBankAccountId.get(account.getId());
                if (la == null) {
                    if (missingLedgerAccounts.size() < MAX_REPORT_DETAILS) {
                        missingLedgerAccounts.add(account.getId());
                    } else {
                        detailsTruncated = true;
                    }
                    continue;
                }

                JournalEntryLineRepository.LedgerBalanceProjection totals = totalsByLedgerId.get(la.getId());
                BigDecimal totalDebit = totals != null && totals.getTotalDebit() != null
                        ? totals.getTotalDebit() : BigDecimal.ZERO;
                BigDecimal totalCredit = totals != null && totals.getTotalCredit() != null
                        ? totals.getTotalCredit() : BigDecimal.ZERO;

                BigDecimal ledgerCalculatedBalance = LedgerDomainValidator.calculateAccountBalance(
                        la.getAccountType(),
                        la.getNormalBalance(),
                        totalDebit,
                        totalCredit
                );

                BigDecimal accountBalance = account.getBalance() != null ? account.getBalance() : BigDecimal.ZERO;

                if (ledgerCalculatedBalance.compareTo(accountBalance) == 0) {
                    matchedAccounts++;
                } else {
                    discrepancyCount++;
                    if (discrepancies.size() < MAX_REPORT_DETAILS) {
                        discrepancies.add(new ReconciliationReportDto.DiscrepancyItem(
                                account.getId(),
                                account.getIban(),
                                accountBalance,
                                ledgerCalculatedBalance,
                                accountBalance.subtract(ledgerCalculatedBalance)
                        ));
                    } else {
                        detailsTruncated = true;
                    }
                }
            }

            pageNumber++;
        } while (accountPage.hasNext());

        Page<Long> unbalancedPage = journalEntryLineRepository.findUnbalancedPostedJournalEntryIds(
                PageRequest.of(0, MAX_REPORT_DETAILS)
        );
        if (unbalancedPage.hasNext()) {
            detailsTruncated = true;
        }

        ReconciliationReportDto report = new ReconciliationReportDto(
                totalAccountsChecked,
                matchedAccounts,
                discrepancyCount,
                discrepancies,
                missingLedgerAccounts,
                unbalancedPage.getContent()
        );
        report.setDetailsTruncated(detailsTruncated);
        return report;
    }
}

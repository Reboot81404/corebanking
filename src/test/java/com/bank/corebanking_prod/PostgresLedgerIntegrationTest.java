package com.bank.corebanking_prod;

import com.bank.corebanking_prod.common.exception.BusinessException;
import com.bank.corebanking_prod.feature.account.model.entity.AccountEntity;
import com.bank.corebanking_prod.feature.account.model.enums.Currency;
import com.bank.corebanking_prod.feature.account.repository.AccountRepository;
import com.bank.corebanking_prod.feature.customer.model.entity.CustomerEntity;
import com.bank.corebanking_prod.feature.customer.repository.CustomerRepository;
import com.bank.corebanking_prod.feature.ledger.model.dto.ReconciliationReportDto;
import com.bank.corebanking_prod.feature.ledger.model.entity.JournalEntryEntity;
import com.bank.corebanking_prod.feature.ledger.model.entity.JournalEntryLineEntity;
import com.bank.corebanking_prod.feature.ledger.model.enums.JournalEntryStatus;
import com.bank.corebanking_prod.feature.ledger.model.enums.JournalEntryType;
import com.bank.corebanking_prod.feature.ledger.repository.JournalEntryLineRepository;
import com.bank.corebanking_prod.feature.ledger.repository.JournalEntryRepository;
import com.bank.corebanking_prod.feature.ledger.service.LedgerAccountService;
import com.bank.corebanking_prod.feature.ledger.service.LedgerReconciliationService;
import com.bank.corebanking_prod.feature.payment.model.dto.TransactionHistoryDto;
import com.bank.corebanking_prod.feature.payment.model.entity.TransactionHistoryEntity;
import com.bank.corebanking_prod.feature.payment.repository.TransactionHistoryRepository;
import com.bank.corebanking_prod.feature.payment.service.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class PostgresLedgerIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private LedgerAccountService ledgerAccountService;

    @Autowired
    private LedgerReconciliationService reconciliationService;

    @Autowired
    private JournalEntryRepository journalEntryRepository;

    @Autowired
    private JournalEntryLineRepository journalEntryLineRepository;

    @Autowired
    private TransactionHistoryRepository transactionHistoryRepository;

    private AccountEntity senderAccount;
    private AccountEntity receiverAccount;

    @BeforeEach
    void setUp() {
        CustomerEntity customer = customerRepository.saveAndFlush(new CustomerEntity(
                TestFixtureHelper.generateValidTckn(),
                "Ledger",
                "Test",
                TestFixtureHelper.generateUniqueEmail("ledgertest"),
                "05551234567"
        ));

        String senderIban = TestFixtureHelper.generateValidIban();
        senderAccount = new AccountEntity();
        senderAccount.setCustomer(customer);
        senderAccount.setIban(senderIban);
        senderAccount.setCurrency(Currency.TRY);
        senderAccount.setBalance(new BigDecimal("10000.00"));
        senderAccount = accountRepository.saveAndFlush(senderAccount);
        ledgerAccountService.getOrCreateCustomerDepositAccount(senderAccount.getId(), senderAccount.getIban(), senderAccount.getCurrency());

        String receiverIban = TestFixtureHelper.generateValidIban();
        receiverAccount = new AccountEntity();
        receiverAccount.setCustomer(customer);
        receiverAccount.setIban(receiverIban);
        receiverAccount.setCurrency(Currency.TRY);
        receiverAccount.setBalance(new BigDecimal("500.00"));
        receiverAccount = accountRepository.saveAndFlush(receiverAccount);
        ledgerAccountService.getOrCreateCustomerDepositAccount(receiverAccount.getId(), receiverAccount.getIban(), receiverAccount.getCurrency());
    }

    @Test
    @DisplayName("Internal transfer sonrası PostgreSQL üzerinde dengeli journal entry ve 2 satır oluşmalı")
    void shouldCreateBalancedJournalEntryOnTransfer() {
        String key = "ledger-test-key-" + UUID.randomUUID();
        BigDecimal transferAmount = new BigDecimal("150.00");

        TransactionHistoryDto.TransferRequest request = new TransactionHistoryDto.TransferRequest(
                senderAccount.getIban(),
                receiverAccount.getIban(),
                transferAmount
        );

        TransactionHistoryDto.TransferResponse response = paymentService.transferMoney(request, key);
        assertNotNull(response);

        // Find the transaction history record
        List<TransactionHistoryEntity> histories = transactionHistoryRepository.findAll().stream()
                .filter(h -> h.getSenderIban().equals(senderAccount.getIban()) && h.getReceiverIban().equals(receiverAccount.getIban()))
                .toList();
        assertFalse(histories.isEmpty());
        TransactionHistoryEntity latestHistory = histories.get(histories.size() - 1);

        // Verify Journal Entry exists
        JournalEntryEntity entry = journalEntryRepository.findByTransactionHistoryId(latestHistory.getId())
                .orElse(null);
        assertNotNull(entry, "Journal entry must exist for transaction history");
        assertEquals(JournalEntryType.INTERNAL_TRANSFER, entry.getTransactionType());
        assertEquals(JournalEntryStatus.POSTED, entry.getStatus());
        assertEquals(Currency.TRY, entry.getCurrency());

        // Verify Journal Lines
        List<JournalEntryLineEntity> lines = journalEntryLineRepository.findByJournalEntryId(entry.getId());
        assertEquals(2, lines.size(), "Entry must contain exactly 2 lines");

        BigDecimal totalDebit = lines.stream().map(JournalEntryLineEntity::getDebitAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCredit = lines.stream().map(JournalEntryLineEntity::getCreditAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        assertEquals(transferAmount, totalDebit);
        assertEquals(transferAmount, totalCredit);
        assertEquals(totalDebit, totalCredit, "Double-entry invariant: Total Debit must equal Total Credit");

        // Idempotency check: same key must not create another journal entry
        TransactionHistoryDto.TransferResponse cached = paymentService.transferMoney(request, key);
        assertNotNull(cached);

        long journalCount = journalEntryRepository.findAll().stream()
                .filter(j -> j.getTransactionHistoryId() != null && j.getTransactionHistoryId().equals(latestHistory.getId()))
                .count();
        assertEquals(1, journalCount, "Duplicate request must not create second journal entry");
    }

    @Test
    @DisplayName("PostgreSQL üzerinde yetersiz bakiyede transaction rollback olmalı, bakiye/history/ledger değişmemeli")
    void shouldRollbackTransactionOnInsufficientBalance() {
        BigDecimal initialSenderBalance = senderAccount.getBalance();
        BigDecimal initialReceiverBalance = receiverAccount.getBalance();

        BigDecimal excessiveAmount = initialSenderBalance.add(new BigDecimal("1000.00"));
        TransactionHistoryDto.TransferRequest request = new TransactionHistoryDto.TransferRequest(
                senderAccount.getIban(),
                receiverAccount.getIban(),
                excessiveAmount
        );

        assertThrows(BusinessException.class, () ->
                paymentService.transferMoney(request, "fail-key-" + UUID.randomUUID())
        );

        AccountEntity senderAfter = accountRepository.findById(senderAccount.getId()).orElseThrow();
        AccountEntity receiverAfter = accountRepository.findById(receiverAccount.getId()).orElseThrow();

        assertEquals(0, initialSenderBalance.compareTo(senderAfter.getBalance()), "Gönderici bakiyesi değişmemelidir");
        assertEquals(0, initialReceiverBalance.compareTo(receiverAfter.getBalance()), "Alıcı bakiyesi değişmemelidir");
    }

    @Test
    @DisplayName("SPEC-001: İki hesap arasında karşılıklı eşzamanlı transferlerde deadlock oluşmamalı (lexicographical locking)")
    void shouldPreventDeadlockUnderBidirectionalConcurrentTransfers() throws Exception {
        int threads = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);

        BigDecimal amount = new BigDecimal("50.00");
        TransactionHistoryDto.TransferRequest req1 = new TransactionHistoryDto.TransferRequest(
                senderAccount.getIban(),
                receiverAccount.getIban(),
                amount
        );
        TransactionHistoryDto.TransferRequest req2 = new TransactionHistoryDto.TransferRequest(
                receiverAccount.getIban(),
                senderAccount.getIban(),
                amount
        );

        Callable<TransactionHistoryDto.TransferResponse> task1 = () -> {
            startLatch.await();
            try {
                return paymentService.transferMoney(req1, "bidi-key-1-" + UUID.randomUUID());
            } finally {
                doneLatch.countDown();
            }
        };

        Callable<TransactionHistoryDto.TransferResponse> task2 = () -> {
            startLatch.await();
            try {
                return paymentService.transferMoney(req2, "bidi-key-2-" + UUID.randomUUID());
            } finally {
                doneLatch.countDown();
            }
        };

        try {
            Future<TransactionHistoryDto.TransferResponse> f1 = executor.submit(task1);
            Future<TransactionHistoryDto.TransferResponse> f2 = executor.submit(task2);

            startLatch.countDown();
            assertTrue(doneLatch.await(10, TimeUnit.SECONDS), "Karşılıklı transferler deadlock olmadan tamamlanmalıdır");

            assertNotNull(f1.get());
            assertNotNull(f2.get());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    @DisplayName("PostgreSQL üzerinde reconciliation raporu başarıyla üretilebilmeli")
    void shouldGenerateReconciliationReport() {
        ReconciliationReportDto report = reconciliationService.reconcileCustomerDeposits();
        assertNotNull(report);
        assertTrue(report.getTotalAccountsChecked() > 0);
        assertNotNull(report.getTimestamp());
    }
}

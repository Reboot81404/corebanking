package com.bank.corebanking_prod;

import com.bank.corebanking_prod.feature.account.model.entity.AccountEntity;
import com.bank.corebanking_prod.feature.account.model.enums.Currency;
import com.bank.corebanking_prod.feature.account.repository.AccountRepository;
import com.bank.corebanking_prod.feature.auth.model.entity.UserIdentityEntity;
import com.bank.corebanking_prod.feature.auth.model.enums.UserRole;
import com.bank.corebanking_prod.feature.auth.model.enums.UserStatus;
import com.bank.corebanking_prod.feature.auth.repository.UserIdentityRepository;
import com.bank.corebanking_prod.feature.auth.security.AuthenticatedUser;
import com.bank.corebanking_prod.feature.auth.service.JwtTokenService;
import com.bank.corebanking_prod.feature.customer.model.entity.CustomerEntity;
import com.bank.corebanking_prod.feature.customer.repository.CustomerRepository;
import com.bank.corebanking_prod.feature.ledger.repository.JournalEntryRepository;
import com.bank.corebanking_prod.feature.ledger.service.LedgerAccountService;
import com.bank.corebanking_prod.feature.payment.model.dto.TransactionHistoryDto;
import com.bank.corebanking_prod.feature.payment.repository.PaymentIdempotencyRepository;
import com.bank.corebanking_prod.feature.payment.repository.TransactionHistoryRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class PostgresPaymentIdempotencyIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenService jwtTokenService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private UserIdentityRepository userIdentityRepository;

    @Autowired
    private TransactionHistoryRepository transactionHistoryRepository;

    @Autowired
    private PaymentIdempotencyRepository paymentIdempotencyRepository;

    @Autowired
    private LedgerAccountService ledgerAccountService;

    @Autowired
    private JournalEntryRepository journalEntryRepository;

    private String senderIban;
    private String receiverIban;
    private String bearerToken;

    @BeforeEach
    void setUp() {
        CustomerEntity customer = customerRepository.saveAndFlush(new CustomerEntity(
                TestFixtureHelper.generateValidTckn(),
                "Idem",
                "Tester",
                TestFixtureHelper.generateUniqueEmail("idemtest"),
                "05551234567"
        ));

        senderIban = TestFixtureHelper.generateValidIban();
        AccountEntity sender = new AccountEntity();
        sender.setCustomer(customer);
        sender.setIban(senderIban);
        sender.setBalance(new BigDecimal("1000.00"));
        sender.setCurrency(Currency.TRY);
        accountRepository.saveAndFlush(sender);
        ledgerAccountService.getOrCreateCustomerDepositAccount(sender.getId(), sender.getIban(), sender.getCurrency());

        receiverIban = TestFixtureHelper.generateValidIban();
        AccountEntity receiver = new AccountEntity();
        receiver.setCustomer(customer);
        receiver.setIban(receiverIban);
        receiver.setBalance(new BigDecimal("500.00"));
        receiver.setCurrency(Currency.TRY);
        accountRepository.saveAndFlush(receiver);
        ledgerAccountService.getOrCreateCustomerDepositAccount(receiver.getId(), receiver.getIban(), receiver.getCurrency());

        UserIdentityEntity identity = userIdentityRepository.saveAndFlush(new UserIdentityEntity(
                "idem_operator_" + UUID.randomUUID().toString().substring(0, 8),
                "$2a$10$abcdefghijklmnopqrstuvwxyz1234567890abcdefghijklmnopqr",
                UserRole.BANK_OPERATOR,
                UserStatus.ACTIVE,
                null
        ));
        bearerToken = "Bearer " + jwtTokenService.generateToken(identity);
    }

    @Test
    @DisplayName("PostgreSQL: Aynı Idempotency-Key ile eşzamanlı iki HTTP isteğinde bakiye tam bir kez düşmeli ve her iki istek de 200 dönmeli")
    void shouldExecuteOnlyOnceUnderConcurrentRequestsOnPostgres() throws Exception {
        String idempotencyKey = "concurrent-key-" + UUID.randomUUID();
        TransactionHistoryDto.TransferRequest request = new TransactionHistoryDto.TransferRequest(
                senderIban,
                receiverIban,
                new BigDecimal("300.00")
        );
        String payload = objectMapper.writeValueAsString(request);

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        Callable<TransactionHistoryDto.TransferResponse> task = () -> {
            startLatch.await();
            try {
                MvcResult result = mockMvc.perform(post("/api/v1/payments/transfer")
                                .header("Authorization", bearerToken)
                                .header("Idempotency-Key", idempotencyKey)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload))
                        .andExpect(status().isOk())
                        .andReturn();
                return objectMapper.readValue(result.getResponse().getContentAsString(), TransactionHistoryDto.TransferResponse.class);
            } finally {
                doneLatch.countDown();
            }
        };

        try {
            Future<TransactionHistoryDto.TransferResponse> future1 = executor.submit(task);
            Future<TransactionHistoryDto.TransferResponse> future2 = executor.submit(task);

            startLatch.countDown();
            assertTrue(doneLatch.await(15, TimeUnit.SECONDS), "Eşzamanlı istekler zamanında tamamlanmalıdır");

            TransactionHistoryDto.TransferResponse resp1 = future1.get();
            TransactionHistoryDto.TransferResponse resp2 = future2.get();

            assertNotNull(resp1);
            assertNotNull(resp2);
            assertEquals(resp1.getAmount(), resp2.getAmount());
            assertEquals(resp1.getSenderIban(), resp2.getSenderIban());
            assertEquals(resp1.getReceiverIban(), resp2.getReceiverIban());

            AccountEntity senderAfter = accountRepository.findByIban(senderIban).orElseThrow();
            AccountEntity receiverAfter = accountRepository.findByIban(receiverIban).orElseThrow();

            assertEquals(0, new BigDecimal("700.00").compareTo(senderAfter.getBalance()), "Bakiye tam olarak bir kez düşmeliydi");
            assertEquals(0, new BigDecimal("800.00").compareTo(receiverAfter.getBalance()), "Alıcı bakiyesi tam olarak bir kez artmalıydı");

            long historyCount = transactionHistoryRepository.findAll().stream()
                    .filter(h -> h.getSenderIban().equals(senderIban) && h.getReceiverIban().equals(receiverIban))
                    .count();
            assertEquals(1, historyCount, "Tam olarak bir transaction history kaydı oluşmalıdır");

            long idempotencyCount = paymentIdempotencyRepository.findAll().stream()
                    .filter(p -> idempotencyKey.equals(p.getIdempotencyKey()))
                    .count();
            assertEquals(1, idempotencyCount, "Tam olarak bir idempotency kaydı oluşmalıdır");
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    @DisplayName("PostgreSQL: Aynı key farklı tutarla çağrıldığında HTTP 409 Conflict dönmeli")
    void shouldThrowConflictWhenKeyReusedWithDifferentPayloadOnPostgres() throws Exception {
        String idempotencyKey = "conflict-key-" + UUID.randomUUID();
        TransactionHistoryDto.TransferRequest req1 = new TransactionHistoryDto.TransferRequest(
                senderIban,
                receiverIban,
                new BigDecimal("100.00")
        );
        mockMvc.perform(post("/api/v1/payments/transfer")
                        .header("Authorization", bearerToken)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isOk());

        TransactionHistoryDto.TransferRequest req2 = new TransactionHistoryDto.TransferRequest(
                senderIban,
                receiverIban,
                new BigDecimal("200.00")
        );

        mockMvc.perform(post("/api/v1/payments/transfer")
                        .header("Authorization", bearerToken)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isConflict());

        AccountEntity senderAfter = accountRepository.findByIban(senderIban).orElseThrow();
        assertEquals(0, new BigDecimal("900.00").compareTo(senderAfter.getBalance()), "İkinci transfer bakiyeyi değiştirmemelidir");
    }
}

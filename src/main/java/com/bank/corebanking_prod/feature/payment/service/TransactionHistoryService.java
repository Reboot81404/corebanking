package com.bank.corebanking_prod.feature.payment.service;

import com.bank.corebanking_prod.feature.account.model.dto.AccountDto;
import com.bank.corebanking_prod.feature.account.service.AccountService;
import com.bank.corebanking_prod.feature.payment.model.dto.TransactionHistoryDto;
import com.bank.corebanking_prod.feature.payment.model.entity.TransactionHistoryEntity;
import com.bank.corebanking_prod.feature.payment.repository.TransactionHistoryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class TransactionHistoryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AccountService accountService;
    private final TransactionHistoryRepository transactionHistoryRepository;

    public TransactionHistoryService(
            AccountService accountService,
            TransactionHistoryRepository transactionHistoryRepository) {
        this.accountService = accountService;
        this.transactionHistoryRepository = transactionHistoryRepository;
    }

    @Transactional(readOnly = true)
    public Page<TransactionHistoryDto.TransactionItemResponse> getAccountTransactions(
            Long accountId,
            TransactionHistoryDto.TransactionDirection direction,
            LocalDateTime from,
            LocalDateTime to,
            int page,
            int size) {

        if (page < 0) {
            throw new IllegalArgumentException("Page index must not be negative.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        if (from != null && to != null && !from.isBefore(to)) {
            throw new IllegalArgumentException("'from' timestamp must be strictly before 'to' timestamp.");
        }

        AccountDto.Response account = accountService.getAccountById(accountId);
        String accountIban = account.getIban();
        Pageable pageable = PageRequest.of(page, size);

        TransactionHistoryDto.TransactionDirection effectiveDirection =
                direction != null ? direction : TransactionHistoryDto.TransactionDirection.ALL;

        Page<TransactionHistoryEntity> entities = switch (effectiveDirection) {
            case DEBIT -> transactionHistoryRepository.findAccountDebits(accountIban, from, to, pageable);
            case CREDIT -> transactionHistoryRepository.findAccountCredits(accountIban, from, to, pageable);
            case ALL -> transactionHistoryRepository.findAccountTransactions(accountIban, from, to, pageable);
        };

        return entities.map(entity -> mapToItemResponse(entity, accountIban));
    }

    private TransactionHistoryDto.TransactionItemResponse mapToItemResponse(
            TransactionHistoryEntity entity,
            String accountIban) {

        boolean isDebit = accountIban.equals(entity.getSenderIban());
        String direction = isDebit ? "DEBIT" : "CREDIT";
        String counterpartyIban = isDebit ? entity.getReceiverIban() : entity.getSenderIban();

        return new TransactionHistoryDto.TransactionItemResponse(
                entity.getId(),
                "INTERNAL_TRANSFER",
                direction,
                entity.getAmount(),
                entity.getCurrency() != null ? entity.getCurrency().name() : null,
                entity.getTimestamp(),
                maskIban(counterpartyIban)
        );
    }

    private String maskIban(String iban) {
        if (iban == null || iban.length() < 8) {
            return "****";
        }
        return iban.substring(0, 4) + "******************" + iban.substring(iban.length() - 4);
    }
}

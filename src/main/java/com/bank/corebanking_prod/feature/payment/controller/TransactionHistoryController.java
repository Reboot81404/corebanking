package com.bank.corebanking_prod.feature.payment.controller;

import com.bank.corebanking_prod.feature.payment.model.dto.TransactionHistoryDto;
import com.bank.corebanking_prod.feature.payment.service.TransactionHistoryService;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/accounts")
public class TransactionHistoryController {

    private final TransactionHistoryService transactionHistoryService;

    public TransactionHistoryController(TransactionHistoryService transactionHistoryService) {
        this.transactionHistoryService = transactionHistoryService;
    }

    @GetMapping("/{accountId}/transactions")
    @PreAuthorize("@resourceOwnershipService.canAccessAccount(#accountId)")
    public ResponseEntity<Page<TransactionHistoryDto.TransactionItemResponse>> getAccountTransactions(
            @PathVariable Long accountId,
            @RequestParam(defaultValue = "ALL") TransactionHistoryDto.TransactionDirection direction,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Page<TransactionHistoryDto.TransactionItemResponse> transactions =
                transactionHistoryService.getAccountTransactions(accountId, direction, from, to, page, size);
        return ResponseEntity.ok(transactions);
    }
}

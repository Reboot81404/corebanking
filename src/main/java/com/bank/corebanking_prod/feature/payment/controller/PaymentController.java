package com.bank.corebanking_prod.feature.payment.controller;

import com.bank.corebanking_prod.common.exception.IdempotencyConflictException;
import com.bank.corebanking_prod.common.exception.InvalidIdempotencyKeyException;
import com.bank.corebanking_prod.feature.auth.security.AuthenticatedUser;
import com.bank.corebanking_prod.feature.payment.model.dto.TransactionHistoryDto;
import com.bank.corebanking_prod.feature.payment.service.PaymentService;
import com.bank.corebanking_prod.feature.payment.util.IdempotencyExceptionClassifier;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/transfer")
    @PreAuthorize("@resourceOwnershipService.canInitiateTransferFrom(#request.senderIban)")
    public ResponseEntity<TransactionHistoryDto.TransferResponse> transferMoney(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody TransactionHistoryDto.TransferRequest request,
            Authentication authentication) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new InvalidIdempotencyKeyException("Idempotency-Key header is required.");
        }

        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)
                || user.getId() == null || user.getId() <= 0) {
            throw new AccessDeniedException("An authenticated identity is required for transfer processing.");
        }

        String trimmedKey = idempotencyKey.trim();
        TransactionHistoryDto.TransferResponse response;
        try {
            response = paymentService.transferMoney(request, trimmedKey, user.getId());
        } catch (DataIntegrityViolationException ex) {
            if (IdempotencyExceptionClassifier.isIdempotencyConstraintViolation(ex)) {
                response = recoverDuplicateTransfer(request, trimmedKey, user.getId());
            } else {
                throw ex;
            }
        }

        return ResponseEntity.ok(response);
    }

    private TransactionHistoryDto.TransferResponse recoverDuplicateTransfer(
            TransactionHistoryDto.TransferRequest request,
            String idempotencyKey,
            Long principalId) {
        int maxAttempts = 5;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return paymentService.resolveDuplicateInNewTransaction(request, idempotencyKey, principalId);
            } catch (IdempotencyConflictException ex) {
                if (attempt < maxAttempts && ex.getMessage() != null && ex.getMessage().contains("Concurrent transfer conflict")) {
                    try {
                        Thread.sleep(30);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw ex;
                    }
                    continue;
                }
                throw ex;
            }
        }
        return paymentService.resolveDuplicateInNewTransaction(request, idempotencyKey, principalId);
    }
}

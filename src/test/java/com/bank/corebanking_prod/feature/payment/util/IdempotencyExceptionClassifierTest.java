package com.bank.corebanking_prod.feature.payment.util;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class IdempotencyExceptionClassifierTest {

    @Test
    @DisplayName("Should detect idempotency unique constraint violation from Hibernate ConstraintViolationException")
    void shouldDetectFromHibernateConstraintViolation() {
        ConstraintViolationException cve = new ConstraintViolationException(
                "could not execute statement",
                new SQLException("duplicate key", "23505"),
                "uk_payment_idempotency"
        );
        DataIntegrityViolationException dive = new DataIntegrityViolationException("Conflict", cve);

        assertTrue(IdempotencyExceptionClassifier.isIdempotencyConstraintViolation(dive));
    }

    @Test
    @DisplayName("Should detect idempotency unique constraint violation from exception message")
    void shouldDetectFromMessage() {
        DataIntegrityViolationException dive = new DataIntegrityViolationException(
                "ERROR: duplicate key value violates unique constraint \"uk_payment_idempotency\""
        );

        assertTrue(IdempotencyExceptionClassifier.isIdempotencyConstraintViolation(dive));
    }

    @Test
    @DisplayName("Should reject unrelated constraint violation")
    void shouldRejectUnrelatedConstraint() {
        ConstraintViolationException cve = new ConstraintViolationException(
                "could not execute statement",
                new SQLException("foreign key violation", "23503"),
                "fk_accounts_customer"
        );
        DataIntegrityViolationException dive = new DataIntegrityViolationException("Conflict", cve);

        assertFalse(IdempotencyExceptionClassifier.isIdempotencyConstraintViolation(dive));
    }

    @Test
    @DisplayName("Should handle null safely")
    void shouldHandleNull() {
        assertFalse(IdempotencyExceptionClassifier.isIdempotencyConstraintViolation(null));
    }
}

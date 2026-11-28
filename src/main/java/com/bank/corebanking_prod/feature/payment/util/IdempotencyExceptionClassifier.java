package com.bank.corebanking_prod.feature.payment.util;

import org.hibernate.exception.ConstraintViolationException;

import java.util.Locale;

public final class IdempotencyExceptionClassifier {

    public static final String IDEMPOTENCY_CONSTRAINT_NAME = "uk_payment_idempotency";

    private IdempotencyExceptionClassifier() {}

    /**
     * Determines whether the given throwable was caused specifically by a unique constraint
     * violation on the idempotency table/key (uk_payment_idempotency).
     */
    public static boolean isIdempotencyConstraintViolation(Throwable throwable) {
        if (throwable == null) {
            return false;
        }

        Throwable current = throwable;
        while (current != null) {
            if (current instanceof ConstraintViolationException cve) {
                String constraintName = cve.getConstraintName();
                if (constraintName != null && constraintName.toLowerCase(Locale.ROOT).contains(IDEMPOTENCY_CONSTRAINT_NAME)) {
                    return true;
                }
            }

            String message = current.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains(IDEMPOTENCY_CONSTRAINT_NAME)) {
                return true;
            }

            current = current.getCause();
        }

        return false;
    }
}

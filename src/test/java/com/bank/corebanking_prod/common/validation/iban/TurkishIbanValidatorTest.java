package com.bank.corebanking_prod.common.validation.iban;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class TurkishIbanValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "TR200000000000000000000001",
            "TR900000000000000000000002",
            "TR710000000100000000000000"
    })
    @DisplayName("Valid Turkish IBANs with correct MOD-97 check digits must be accepted")
    void shouldAcceptValidTurkishIbans(String validIban) {
        assertTrue(TurkishIbanValidator.isValid(validIban));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "TR000000000000000000000000",
            "TR100000000000000000000001", // check digits corrupted
            "TR210000000000000000000001", // one digit difference
            "TR990000000000000000000002"
    })
    @DisplayName("Syntactically shaped IBANs with invalid check digits must be rejected")
    void shouldRejectInvalidChecksumIbans(String invalidChecksumIban) {
        assertFalse(TurkishIbanValidator.isValid(invalidChecksumIban));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "   ",
            "TR",
            "TR12345",
            "TR20000000000000000000000",   // 25 chars (too short)
            "TR2000000000000000000000001", // 27 chars (too long)
            "DE200000000000000000000001", // non-TR country
            "tr200000000000000000000001", // lowercase
            "TR20000000000000000000000A"  // non-numeric body
    })
    @DisplayName("Malformed length, prefix, or characters must be rejected")
    void shouldRejectMalformedIbans(String malformedIban) {
        assertFalse(TurkishIbanValidator.isValid(malformedIban));
    }

    @Test
    @DisplayName("Null IBAN must be rejected")
    void shouldRejectNullIban() {
        assertFalse(TurkishIbanValidator.isValid(null));
    }
}

package com.bank.corebanking_prod.common.validation.iban;

public final class TurkishIbanValidator {

    public static final String TURKEY_COUNTRY_CODE_NUMERIC = "2927";
    public static final String TURKISH_IBAN_REGEX = "^TR[0-9]{24}$";

    private TurkishIbanValidator() {}

    /**
     * Verifies that the given IBAN adheres to Turkish IBAN specifications:
     * - Must start with 'TR' followed by exactly 24 digits (total 26 characters).
     * - Check digits must satisfy MOD-97 verification (remainder == 1).
     */
    public static boolean isValid(String iban) {
        if (iban == null || !iban.matches(TURKISH_IBAN_REGEX)) {
            return false;
        }

        // Convert TR to 2927 and move check digits to the end.
        String rearranged = iban.substring(4)
                + TURKEY_COUNTRY_CODE_NUMERIC
                + iban.substring(2, 4);

        return calculateMod97(rearranged) == 1;
    }

    public static int calculateMod97(String numericValue) {
        int remainder = 0;

        for (int i = 0; i < numericValue.length(); i++) {
            char current = numericValue.charAt(i);
            if (current < '0' || current > '9') {
                throw new IllegalArgumentException("MOD-97 input must contain only digits.");
            }
            remainder = (remainder * 10 + (current - '0')) % 97;
        }

        return remainder;
    }
}

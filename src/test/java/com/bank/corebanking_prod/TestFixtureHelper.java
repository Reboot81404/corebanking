package com.bank.corebanking_prod;

import com.bank.corebanking_prod.common.validation.iban.TurkishIbanValidator;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

public final class TestFixtureHelper {

    private static final AtomicLong COUNTER = new AtomicLong(System.currentTimeMillis() % 100000000L);

    private TestFixtureHelper() {}

    public static String generateValidIban() {
        long seq = COUNTER.incrementAndGet();
        String bban = String.format(Locale.ROOT, "000010%016d", seq);
        int rem = TurkishIbanValidator.calculateMod97(bban + TurkishIbanValidator.TURKEY_COUNTRY_CODE_NUMERIC + "00");
        int checkDigits = 98 - rem;
        return String.format(Locale.ROOT, "TR%02d%s", checkDigits, bban);
    }

    public static String generateValidTckn() {
        long seed = COUNTER.incrementAndGet();
        long baseNum = 100_000_000L + (seed % 800_000_000L);
        String s = Long.toString(baseNum);
        int[] digits = new int[9];
        for (int i = 0; i < 9; i++) {
            digits[i] = s.charAt(i) - '0';
        }
        int oddSum = digits[0] + digits[2] + digits[4] + digits[6] + digits[8];
        int evenSum = digits[1] + digits[3] + digits[5] + digits[7];
        int tenth = ((oddSum * 7) - evenSum) % 10;
        if (tenth < 0) {
            tenth += 10;
        }
        int firstTenSum = 0;
        for (int i = 0; i < 9; i++) {
            firstTenSum += digits[i];
        }
        firstTenSum += tenth;
        int eleventh = firstTenSum % 10;

        return s + tenth + eleventh;
    }

    public static String generateUniqueEmail(String prefix) {
        return prefix + "_" + COUNTER.incrementAndGet() + "@example.com";
    }
}

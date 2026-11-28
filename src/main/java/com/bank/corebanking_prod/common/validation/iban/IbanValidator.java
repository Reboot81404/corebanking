package com.bank.corebanking_prod.common.validation.iban;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class IbanValidator implements ConstraintValidator<ValidIban, String> {

    @Override
    public boolean isValid(String iban, ConstraintValidatorContext context) {
        if (iban == null) {
            // Nullability is validated by @NotNull / @NotBlank
            return true;
        }
        return TurkishIbanValidator.isValid(iban);
    }
}

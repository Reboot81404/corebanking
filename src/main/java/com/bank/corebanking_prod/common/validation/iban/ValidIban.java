package com.bank.corebanking_prod.common.validation.iban;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Constraint(validatedBy = IbanValidator.class)
@Target({
        ElementType.FIELD,
        ElementType.PARAMETER
})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidIban {

    String message() default "Invalid Turkish IBAN check digits.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}

package com.catalogue.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class SafeCatalogueTextValidator implements ConstraintValidator<SafeCatalogueText, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        return InputSecurityValidator.isSafeText(value);
    }
}

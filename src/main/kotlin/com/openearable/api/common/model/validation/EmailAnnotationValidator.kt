package com.openearable.api.common.model.validation

import com.openearable.api.common.model.util.MailValidator
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext

class EmailAnnotationValidator : ConstraintValidator<ValidEmail, String> {
    override fun isValid(value: String?, context: ConstraintValidatorContext): Boolean {
        return value != null && MailValidator.isValid(value)
    }
}

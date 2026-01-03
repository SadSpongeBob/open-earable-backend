package com.openearable.api.common.model.util

import java.util.regex.Pattern
import org.apache.commons.validator.routines.EmailValidator
import org.springframework.stereotype.Component

@Component
object MailValidator {
    private const val EMAIL_PATTERN = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    private val PATTERN: Pattern = Pattern.compile(EMAIL_PATTERN)

    private val emailValidator: EmailValidator = EmailValidator.getInstance(false, true)

    /**
     * Validates the given [emailAddress]. Returns `true` if the email is in a valid format.
     *
     * @author SadSpongeBob
     */
    fun isValid(emailAddress: String): Boolean {
        return emailValidator.isValid(emailAddress) || PATTERN.matcher(emailAddress).matches()
    }
}

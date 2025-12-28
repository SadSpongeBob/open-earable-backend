package com.openearable.api.auth.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import com.openearable.api.common.model.validation.ValidEmail
import org.passay.LengthRule
import org.passay.PasswordData
import org.passay.PasswordValidator
import org.passay.RuleResult
import org.passay.WhitespaceRule

data class SignUpRequest(
    @JsonProperty("name") val name: String,
    @field:ValidEmail @JsonProperty("emailAddress") val emailAddress: String,
    @JsonProperty("password") val password: String,
) {
    fun isValid(): Pair<Boolean, String?> {
        val validator = PasswordValidator(LengthRule(8, 30), WhitespaceRule())
        val result: RuleResult = validator.validate(PasswordData(password))
        val resolveMessage =
            if (!nameIsValid()) {
                "Username is invalid"
            } else {
                when (result.isValid) {
                    true -> null
                    false -> validator.getMessages(result)[0]
                }
            }
        return Pair(nameIsValid() && result.isValid, resolveMessage)
    }

    private fun nameIsValid(): Boolean {
        val nameRegex = Regex("^[A-Za-z]+(?: [A-Za-z]+)*\$")
        return name.matches(nameRegex)
    }
}

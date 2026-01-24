package com.openearable.api.auth.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import com.openearable.api.common.model.validation.ValidEmail
import jakarta.validation.constraints.NotBlank
import org.passay.LengthRule
import org.passay.PasswordData
import org.passay.PasswordValidator
import org.passay.RuleResult
import org.passay.WhitespaceRule

data class UpdateProfileRequest(
    @JsonProperty("name") val name: String,
    @field:ValidEmail @JsonProperty("emailAddress") val emailAddress: String,
    @JsonProperty("password") @field:NotBlank val password: String?,
) {
    fun isValid(): Pair<Boolean, String?> {
        if (!nameIsValid(name)) {
            return Pair(false, "Username is invalid")
        }

        if (password != null) {
            val validator = PasswordValidator(LengthRule(8, 30), WhitespaceRule())
            val result: RuleResult = validator.validate(PasswordData(password))

            if (!result.isValid) {
                return Pair(false, validator.getMessages(result)[0])
            }
        }

        return Pair(true, null)
    }

    private fun nameIsValid(name: String): Boolean {
        val nameRegex = Regex("^[A-Za-z]+(?: [A-Za-z]+)*\$")
        return name.matches(nameRegex)
    }
}


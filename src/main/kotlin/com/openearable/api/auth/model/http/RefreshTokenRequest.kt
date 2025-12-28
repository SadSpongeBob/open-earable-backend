package com.openearable.api.auth.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.NotBlank

data class RefreshTokenRequest(
    @field:NotBlank(message = "Token cannot be blank")
    @JsonProperty("refreshToken")
    val refreshToken: String
)

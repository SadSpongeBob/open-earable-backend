package com.openearable.api.auth.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.NotBlank

data class AuthenticationRequest(
    @field:NotBlank(message = "Email cannot be blank")
    @JsonProperty("emailAddress")
    val emailAddress: String,
    @field:NotBlank(message = "Password cannot be blank")
    @JsonProperty("password")
    val password: String,
)

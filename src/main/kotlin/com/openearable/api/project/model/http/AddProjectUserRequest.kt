package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import com.openearable.api.common.model.validation.ValidEmail
import jakarta.validation.constraints.NotBlank

data class AddProjectUserRequest(
    @JsonProperty("emailAddress") @ValidEmail val emailAddress: String,
    @JsonProperty("role") @NotBlank(message = "Role cannot be blank") val role: String,
)

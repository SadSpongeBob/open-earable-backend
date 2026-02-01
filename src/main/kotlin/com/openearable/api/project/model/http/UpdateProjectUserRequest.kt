package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.NotBlank

data class UpdateProjectUserRequest(
    @JsonProperty("userId") @NotBlank(message = "User ID cannot be blank") val userId: String,
    @JsonProperty("role") @NotBlank(message = "Role cannot be blank") val role: String,
)

package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import com.openearable.api.project.model.entity.ProjectEntity
import jakarta.validation.constraints.NotBlank

data class UpdateProjectUserRequest(
    @JsonProperty("userId") @NotBlank(message = "User ID cannot be blank") val userId: String,
    @JsonProperty("role") val role: ProjectEntity.ProjectRole,
)

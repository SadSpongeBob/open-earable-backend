package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import com.openearable.api.project.model.entity.ProjectEntity
import jakarta.validation.constraints.NotBlank

data class AddProjectUserRequest(
    @JsonProperty("emailAddress") @NotBlank val emailAddress: String,
    @JsonProperty("role") val role: ProjectEntity.ProjectRole,
)

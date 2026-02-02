package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import com.openearable.api.common.model.validation.ValidEmail
import com.openearable.api.project.model.entity.ProjectEntity
import jakarta.validation.constraints.NotNull

data class AddProjectUserRequest(
    @JsonProperty("emailAddress") @ValidEmail val emailAddress: String,
    @JsonProperty("role")
    @NotNull(message = "Role cannot be null")
    val role: ProjectEntity.ProjectRole,
)

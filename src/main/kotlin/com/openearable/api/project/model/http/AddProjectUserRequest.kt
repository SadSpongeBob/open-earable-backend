package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import com.openearable.api.common.model.validation.ValidEmail
import com.openearable.api.project.model.entity.ProjectEntity

data class AddProjectUserRequest(
    @JsonProperty("emailAddress") @ValidEmail val emailAddress: String,
    @JsonProperty("role") val role: ProjectEntity.ProjectRole,
)

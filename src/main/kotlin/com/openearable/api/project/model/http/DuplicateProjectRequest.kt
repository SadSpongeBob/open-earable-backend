package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.NotEmpty

data class DuplicateProjectRequest(
    @JsonProperty("projectIds") @field:NotEmpty(message = "projectIds cannot be empty") val projectIds: List<String>
)

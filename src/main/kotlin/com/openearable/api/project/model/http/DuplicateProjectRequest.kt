package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.NotEmpty

data class DuplicateProjectRequest(
    @JsonProperty("projectIds") val projectIds: List<String>
)

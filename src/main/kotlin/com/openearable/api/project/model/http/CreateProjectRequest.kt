package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.NotBlank

data class CreateProjectRequest(@JsonProperty("name") @field:NotBlank val name: String)

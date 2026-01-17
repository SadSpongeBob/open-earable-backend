package com.openearable.api.recording.model.http

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.NotBlank

@JsonIgnoreProperties(ignoreUnknown = true)
data class UpdateRecordingRequest(
    @JsonProperty("name") @field:NotBlank(message = "Recording name cannot be blank") val name: String,
)


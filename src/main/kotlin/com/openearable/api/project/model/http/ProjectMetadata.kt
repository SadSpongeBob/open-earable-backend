package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty

data class ProjectMetadata(
    @JsonProperty("projectId") val projectId: String,
    @JsonProperty("name") val name: String,
    @JsonProperty("recordingAmount") val recordingAmount: Int,
    @JsonProperty("userAmount") val userAmount: Int,
)

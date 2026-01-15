package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import com.openearable.api.recording.model.http.RecordingDto

data class ProjectDto(
    @JsonProperty("projectId") val projectId: String,
    @JsonProperty("name") val name: String,
    @JsonProperty("userIds") val userIds: List<String>,
    @JsonProperty("ownerId") val ownerId: String,
    @JsonProperty("recordings") val recordings: List<RecordingDto>,
)

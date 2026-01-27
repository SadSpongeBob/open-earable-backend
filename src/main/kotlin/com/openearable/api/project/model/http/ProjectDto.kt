package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.recording.model.http.RecordingDto

data class ProjectDto(
    @JsonProperty("projectId") val projectId: String,
    @JsonProperty("name") val name: String,
    @JsonProperty("users") val users: List<User>,
    @JsonProperty("ownerId") val ownerId: String,
    @JsonProperty("recordings") val recordings: List<RecordingDto>,
) {
    data class User(
        @JsonProperty("userId") val userId: String,
        @JsonProperty("role") val role: ProjectEntity.ProjectRole
    )
}

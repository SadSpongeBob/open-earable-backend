package com.openearable.api.project.model.http

import com.fasterxml.jackson.annotation.JsonProperty
import com.openearable.api.project.model.entity.ProjectEntity

data class ProjectUserDto(
    @JsonProperty("name") val name: String,
    @JsonProperty("emailAddress") val emailAddress: String,
    @JsonProperty("userId") val userId: String,
    @JsonProperty("role") val role: ProjectEntity.ProjectRole,
    @JsonProperty("pictureUrl") val pictureUrl: String?,
)

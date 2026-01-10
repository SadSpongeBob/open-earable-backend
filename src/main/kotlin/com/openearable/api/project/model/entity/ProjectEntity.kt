package com.openearable.api.project.model.entity

import com.openearable.api.common.model.util.IdGenerator
import org.springframework.data.annotation.Id
import org.springframework.data.elasticsearch.annotations.Document
import org.springframework.data.elasticsearch.annotations.Field
import org.springframework.data.elasticsearch.annotations.FieldType

@Document(indexName = "projects_v1")
data class ProjectEntity(
    @Field(name = "projectId", type = FieldType.Keyword)
    @Id
    val projectId: String = IdGenerator.generateId("prj"),
    @Field(name = "projectName", type = FieldType.Text) var projectName: String,
    @Field(name = "users", type = FieldType.Nested) var users: List<ProjectUser>,
    @Field(name = "ownerId", type = FieldType.Keyword) val ownerId: String,
    @Field(name = "recordingIds", type = FieldType.Keyword)
    var recordingIds: List<String> = emptyList(),
) {
    data class ProjectUser(
        @Field(name = "userId", type = FieldType.Keyword) val userId: String,
        @Field(name = "role", type = FieldType.Keyword) var role: ProjectRole,
    )

    enum class ProjectRole {
        VIEWER,
        EDITOR,
        OWNER,
    }
}

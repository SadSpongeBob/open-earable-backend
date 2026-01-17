package com.openearable.api.user.model.entity

import com.openearable.api.common.model.util.IdGenerator
import org.springframework.data.annotation.Id
import org.springframework.data.elasticsearch.annotations.Document
import org.springframework.data.elasticsearch.annotations.Field
import org.springframework.data.elasticsearch.annotations.FieldType

@Document(indexName = "users_v1")
data class UserEntity(
    @Id
    @Field("userId", type = FieldType.Keyword)
    val userId: String = IdGenerator.generateId("usr"),
    @Field("name", type = FieldType.Text) var name: String,
    @Field("emailAddress", type = FieldType.Keyword) var emailAddress: String,
    @Field("password", type = FieldType.Text) var password: String,
    @Field("pictureKey", type = FieldType.Text) var pictureKey: String?,
)

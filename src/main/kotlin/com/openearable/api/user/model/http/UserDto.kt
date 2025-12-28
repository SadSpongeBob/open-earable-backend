package com.openearable.api.user.model.http

import com.fasterxml.jackson.annotation.JsonProperty

data class UserDto(
    @JsonProperty("userId") val userId: String,
    @JsonProperty("name") val name: String,
    @JsonProperty("emailAddress") val emailAddress: String,
    @JsonProperty("photoUrl") val photoUrl: String?,
)

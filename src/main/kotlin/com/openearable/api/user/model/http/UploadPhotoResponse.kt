package com.openearable.api.user.model.http

import com.fasterxml.jackson.annotation.JsonProperty

data class UploadPhotoResponse(
    @JsonProperty("key") val key: String,
    @JsonProperty("uploadUrl") val uploadUrl: String,
    @JsonProperty("requiredHeaders") val requiredHeaders: Map<String, String>,
)

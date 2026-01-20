package com.openearable.api.user.model.http

import com.fasterxml.jackson.annotation.JsonProperty

data class CompletePhotoUploadRequest(@JsonProperty("key") val key: String)

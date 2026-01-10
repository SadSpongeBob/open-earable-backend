package com.openearable.api.storage.model.dto

data class PresignedPut(val url: String, val requiredHeaders: Map<String, String>, val key: String)

package com.openearable.api.storage.model.dto

enum class ContentType(val mime: String) {
    MP4("video/mp4"),
    WEBM("video/webm"),
    JPEG("image/jpeg"),
    PNG("image/png"),
    JSON("application/json"),
    CSV("text/csv"),
    BINARY("application/octet-stream");
}

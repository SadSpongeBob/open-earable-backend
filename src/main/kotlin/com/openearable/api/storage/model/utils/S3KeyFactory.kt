package com.openearable.api.storage.model.utils

import java.util.*

object S3KeyFactory {
    fun videoKey(userId: String, recordingId: String, filename: String): String =
        "$userId/$recordingId/video/${safeName(filename)}"

    fun sensorKey(userId: String, recordingId: String, filename: String): String =
        "$userId/$recordingId/sensors/${UUID.randomUUID()}-${safeName(filename)}"

    fun imageKey(userId: String, filename: String): String =
        "images/$userId/${UUID.randomUUID()}-${safeName(filename)}"

    private fun safeName(name: String): String =
        name.replace(Regex("""[^a-zA-Z0-9.\-_]"""), "_")
}

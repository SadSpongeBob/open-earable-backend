package com.openearable.api.recording.model.entity

import com.openearable.api.common.model.util.IdGenerator
import java.time.Instant
import org.springframework.data.annotation.Id
import org.springframework.data.elasticsearch.annotations.DateFormat
import org.springframework.data.elasticsearch.annotations.Document
import org.springframework.data.elasticsearch.annotations.Field
import org.springframework.data.elasticsearch.annotations.FieldType

@Document(indexName = "recordings_v1")
data class RecordingEntity(
    @Field(name = "recordingId", type = FieldType.Keyword)
    @Id
    val recordingId: String = IdGenerator.generateId("rcd"),
    @Field(name = "name", type = FieldType.Text) val name: String,
    @Field(name = "thumbnailKey", type = FieldType.Text) val thumbnailKey: String?,
    @Field(name = "video", type = FieldType.Object) val video: File,
    @Field(name = "sensors", type = FieldType.Nested) val sensors: List<Sensor>,
    @Field(name = "projectId", type = FieldType.Keyword) var projectId: String?,
    @Field(name = "userId", type = FieldType.Keyword) val userId: String,
    @Field(name = "uploadStatus", type = FieldType.Keyword)
    var uploadStatus: UploadStatus = UploadStatus.PENDING,
) {
    data class Sensor(
        @Field(name = "sensorId", type = FieldType.Keyword)
        val sensorId: String = "sensorIdGeneration",
        @Field(name = "sensorIndex", type = FieldType.Integer) val sensorIndex: Int,
        @Field(name = "name", type = FieldType.Text) val name: String,
        @Field(name = "type", type = FieldType.Keyword) val type: Type,
        @Field(name = "file", type = FieldType.Object) val file: File,
    ) {
        enum class Type {
            HEART_RATE,
            THERMOMETER,
        }
    }

    data class File(
        @Field(name = "filename", type = FieldType.Text) val filename: String,
        @Field(name = "key", type = FieldType.Text) val key: String,
        @Field(
            name = "timestamp",
            type = FieldType.Date,
            format = [DateFormat.date_optional_time, DateFormat.epoch_millis],
        )
        val timestamp: Instant,
        @Field(name = "contentType", type = FieldType.Keyword) val contentType: ContentType,
        @Field(name = "sizeBytes", type = FieldType.Long) val sizeBytes: Long,
    )

    enum class UploadStatus {
        PENDING,
        COMPLETED,
        FAILED,
    }

    enum class ContentType(val mime: String) {
        MP4("video/mp4"),
        WEBM("video/webm"),
        JPEG("image/jpeg"),
        PNG("image/png"),
        JSON("application/json"),
        BINARY("application/octet-stream"),
    }
}

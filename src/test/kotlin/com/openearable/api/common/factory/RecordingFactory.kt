package com.openearable.api.common.factory

import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.recording.model.http.UploadRecordingRequest
import java.time.Instant

object RecordingFactory {
    fun createUploadRequest(
        name: String = com.openearable.api.factories.faker.lordOfTheRings.toString(),
        projectId: String? = IdGenerator.generateId("prj"),
        sensors: List<UploadRecordingRequest.SensorRequest> =
            listOf(createSensorRequest(index = 0), createSensorRequest(index = 1)),
        size: Long = com.openearable.api.factories.faker.random.nextLong(2000000000),
        thumbnailContent: RecordingEntity.ContentType? = RecordingEntity.ContentType.JPEG
    ) =
        UploadRecordingRequest(
            name = name,
            video =
                UploadRecordingRequest.FileRequest(
                    filename = com.openearable.api.factories.faker.file.toString(),
                    contentType = RecordingEntity.ContentType.MP4,
                    sizeBytes = size,
                    timestamp =
                        Instant.now()
                            .minusSeconds(com.openearable.api.factories.faker.random.nextLong(2000)),
                ),
            sensors = sensors,
            projectId = projectId,
            thumbnailContent = thumbnailContent,
        )

    fun createSensorRequest(
        size: Long = com.openearable.api.factories.faker.random.nextLong(50000000),
        index: Int = com.openearable.api.factories.faker.random.nextInt(0, 10),
    ) =
        UploadRecordingRequest.SensorRequest(
            sensorIndex = index,
            name = com.openearable.api.factories.faker.lordOfTheRings.toString(),
            type = RecordingEntity.SensorType.HEART_RATE,
            file =
                UploadRecordingRequest.FileRequest(
                    filename = com.openearable.api.factories.faker.file.toString(),
                    contentType = RecordingEntity.ContentType.JSON,
                    sizeBytes = size,
                    timestamp =
                        Instant.now()
                            .minusSeconds(com.openearable.api.factories.faker.random.nextLong(2000)),
                ),
        )
}

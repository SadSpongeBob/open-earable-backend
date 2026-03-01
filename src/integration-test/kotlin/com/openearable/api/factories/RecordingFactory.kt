package com.openearable.api.factories

import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.storage.model.utils.S3KeyFactory
import java.time.Instant

object RecordingFactory {
    fun createRecordingEntity(
        recordingId: String = IdGenerator.generateId("rcd"),
        userId: String = IdGenerator.generateId("usr"),
        name: String = faker.bigBangTheory.toString(),
        projectId: String? = IdGenerator.generateId("prj"),
    ) =
        RecordingEntity(
            recordingId = recordingId,
            name = name,
            thumbnailKey = S3KeyFactory.imageKey(userId = userId, filename = "thumbnail"),
            video =
                RecordingEntity.File(
                    filename = "video",
                    key =
                        S3KeyFactory.videoKey(
                            userId = userId,
                            recordingId = recordingId,
                            filename = "video",
                        ),
                    timestamp = Instant.now().minusSeconds(faker.random.nextLong(2000)),
                    contentType = RecordingEntity.ContentType.MP4,
                    sizeBytes = faker.random.nextLong(),
                ),
            sensors =
                listOf(
                    createSensor(recordingId = recordingId, userId = userId),
                    createSensor(recordingId = recordingId, userId = userId),
                ),
            projectId = projectId,
            userId = userId,
            uploadStatus = RecordingEntity.UploadStatus.PENDING,
        )

    fun createSensor(
        recordingId: String = IdGenerator.generateId("rcd"),
        userId: String = IdGenerator.generateId("usr"),
    ) =
        RecordingEntity.Sensor(
            sensorId = IdGenerator.generateId("sns"),
            sensorIndex = faker.random.nextInt(0, 10),
            name = faker.bigBangTheory.toString(),
            type = RecordingEntity.SensorType.HEART_RATE,
            file =
                RecordingEntity.File(
                    filename = "video",
                    key =
                        S3KeyFactory.sensorKey(
                            userId = userId,
                            recordingId = recordingId,
                            filename = "video",
                        ),
                    timestamp = Instant.now().minusSeconds(faker.random.nextLong(2000)),
                    contentType = RecordingEntity.ContentType.JSON,
                    sizeBytes = faker.random.nextLong(),
                ),
        )
}

package com.openearable.api.common.factory

import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.recording.model.http.UpdateRecordingRequest
import com.openearable.api.recording.model.http.UploadRecordingRequest
import com.openearable.api.storage.model.utils.S3KeyFactory
import java.time.Instant

object RecordingFactory {
    fun createRecordingEntity(
        recordingId: String = IdGenerator.generateId("rcd"),
        userId: String = IdGenerator.generateId("usr"),
        name: String = com.openearable.api.factories.faker.bigBangTheory.toString(),
        projectId: String? = IdGenerator.generateId("prj"),
        uploadStatus: RecordingEntity.UploadStatus = RecordingEntity.UploadStatus.PENDING,
        thumbnailKey: String? = S3KeyFactory.imageKey(userId = userId, filename = "thumbnail"),
        sensors: List<RecordingEntity.Sensor> =
            listOf(
                createSensor(recordingId = recordingId, userId = userId, index = 0),
                createSensor(recordingId = recordingId, userId = userId, index = 1),
            ),
    ): RecordingEntity {
        val fileName = com.openearable.api.factories.faker.file.toString()
        return RecordingEntity(
            recordingId = recordingId,
            name = name,
            thumbnailKey = thumbnailKey,
            video =
                RecordingEntity.File(
                    filename = fileName,
                    key =
                        S3KeyFactory.videoKey(
                            userId = userId,
                            recordingId = recordingId,
                            filename = fileName,
                        ),
                    timestamp =
                        Instant.now()
                            .minusSeconds(
                                com.openearable.api.factories.faker.random.nextLong(2000)
                            ),
                    contentType = RecordingEntity.ContentType.MP4,
                    sizeBytes = com.openearable.api.factories.faker.random.nextLong(2000000000),
                ),
            sensors = sensors,
            projectId = projectId,
            userId = userId,
            uploadStatus = uploadStatus,
        )
    }

    fun createSensor(
        recordingId: String = IdGenerator.generateId("rcd"),
        userId: String = IdGenerator.generateId("usr"),
        index: Int = com.openearable.api.factories.faker.random.nextInt(0, 10),
    ): RecordingEntity.Sensor {
        val fileName = com.openearable.api.factories.faker.file.toString()
        return RecordingEntity.Sensor(
            sensorId = IdGenerator.generateId("sns"),
            sensorIndex = index,
            name = com.openearable.api.factories.faker.bigBangTheory.toString(),
            type = RecordingEntity.SensorType.HEART_RATE,
            file =
                RecordingEntity.File(
                    filename = fileName,
                    key =
                        S3KeyFactory.sensorKey(
                            userId = userId,
                            recordingId = recordingId,
                            filename = fileName,
                        ),
                    timestamp =
                        Instant.now()
                            .minusSeconds(
                                com.openearable.api.factories.faker.random.nextLong(2000)
                            ),
                    contentType = RecordingEntity.ContentType.JSON,
                    sizeBytes = com.openearable.api.factories.faker.random.nextLong(50000000),
                ),
        )
    }

    fun createUploadRequest(
        name: String = com.openearable.api.factories.faker.lordOfTheRings.toString(),
        projectId: String? = IdGenerator.generateId("prj"),
        sensors: List<UploadRecordingRequest.SensorRequest> =
            listOf(createSensorRequest(index = 0), createSensorRequest(index = 1)),
        size: Long = com.openearable.api.factories.faker.random.nextLong(2000000000),
        thumbnailContent: RecordingEntity.ContentType? = RecordingEntity.ContentType.JPEG,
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

    fun createUpdateRequest(name: String = faker.seinfeld.toString()) =
        UpdateRecordingRequest(name = name)
}

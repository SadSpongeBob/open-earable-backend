package com.openearable.api.recording.interfaces.`in`

import com.ninjasquad.springmockk.MockkBean
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.factories.RecordingFactory
import com.openearable.api.infrastructure.RestTestClient
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.storage.model.dto.FileMetadata
import com.openearable.api.storage.model.dto.PresignedPut
import io.kotest.matchers.collections.shouldBeIn
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.every
import org.json.JSONObject
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.ClassOrderer
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestClassOrder
import org.junit.jupiter.api.TestMethodOrder
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus

@TestClassOrder(ClassOrderer.OrderAnnotation::class)
@DisplayName("Recording Module Integration Tester")
class RecordingIT : RestTestClient() {
    @Autowired private lateinit var recordingRepository: RecordingRepository

    @MockkBean @Autowired private lateinit var storageClient: StorageClient

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(1)
    @DisplayName("Repository Test")
    inner class RepositoryTest {
        @Test
        @Order(1)
        @DisplayName("Recording Save + Load Trip Test")
        fun `recording save + load test`() {
            val userId = IdGenerator.generateId("usr")

            val recordingEntity = RecordingFactory.createRecordingEntity(userId = userId)

            recordingRepository.save(recordingEntity)

            val loaded = recordingRepository.findById(recordingEntity.recordingId)

            loaded.isPresent shouldBe true
            loaded.get().recordingId shouldBe recordingEntity.recordingId
            loaded.get().userId shouldBe userId
        }

        @Test
        @Order(2)
        @DisplayName("Recording Find All By User Test")
        fun `should find all recordings by user id test`() {
            val userId = IdGenerator.generateId("usr")

            val first = RecordingFactory.createRecordingEntity(userId = userId)
            val second = RecordingFactory.createRecordingEntity(userId = userId)
            recordingRepository.save(first)
            recordingRepository.save(second)

            val loaded = recordingRepository.findAllByUserId(userId)

            loaded shouldHaveSize 2
            val recordingIds = loaded.map { it.recordingId }
            recordingIds shouldContain first.recordingId
            recordingIds shouldContain second.recordingId
        }

        @Test
        @Order(3)
        @DisplayName("Recording Exists By Name And Project Test")
        fun `should exist by name and project id test`() {
            val projectId = IdGenerator.generateId("prj")
            val name = faker.funnyName.name()

            val recordingEntity =
                RecordingFactory.createRecordingEntity(name = name, projectId = projectId)
            recordingRepository.save(recordingEntity)

            val result = recordingRepository.existsByNameAndProjectId(name, projectId)
            result shouldBe true
        }

        @Test
        @Order(4)
        @DisplayName("Recording Exists By Name And User Test")
        fun `should exist by name, user id and project id null test`() {
            val name = faker.funnyName.name()
            val userId = IdGenerator.generateId("usr")

            val recordingEntity =
                RecordingFactory.createRecordingEntity(
                    userId = userId,
                    name = name,
                    projectId = null,
                )
            recordingRepository.save(recordingEntity)

            val result = recordingRepository.existsByNameAndUserIdAndProjectIdIsNull(name, userId)
            result shouldBe true
        }

        @Test
        @Order(5)
        @DisplayName("Recording Delete Test")
        fun `should delete recording test`() {
            val userId = IdGenerator.generateId("usr")

            val recordingEntity = RecordingFactory.createRecordingEntity(userId = userId)

            recordingRepository.save(recordingEntity)

            recordingRepository.delete(recordingEntity)

            recordingRepository.findById(recordingEntity.recordingId).isPresent shouldBe false
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(2)
    @DisplayName("Controller Test")
    inner class ControllerTest {
        private fun mockMetadata(entity: RecordingEntity) {
            every { storageClient.getFileMetadata(entity.video.key) } returns
                FileMetadata(
                    contentType = entity.video.contentType.mime,
                    sizeBytes = entity.video.sizeBytes,
                )

            entity.sensors.forEach { sensor ->
                every { storageClient.getFileMetadata(sensor.file.key) } returns
                    FileMetadata(
                        contentType = sensor.file.contentType.mime,
                        sizeBytes = sensor.file.sizeBytes,
                    )
            }

            entity.thumbnailKey?.let { key ->
                every { storageClient.getFileMetadata(key) } returns
                    FileMetadata(
                        contentType = RecordingEntity.ContentType.JPEG.mime,
                        sizeBytes = faker.random.nextLong(1_000_000L),
                    )
            }
        }

        @BeforeEach
        fun mockStorage() {
            every { storageClient.generateGetUrl(any(), any()) } returns faker.internet.domain()
            every { storageClient.generatePutUrl(any(), any()) } answers
                {
                    val key = firstArg<String>()
                    val contentType = secondArg<RecordingEntity.ContentType>()

                    PresignedPut(
                        url = faker.internet.domain(),
                        requiredHeaders = mapOf("Content-Type" to contentType.mime),
                        key = key,
                    )
                }
            every { storageClient.deleteFile(any()) } returns Unit
            every { storageClient.copyFile(any(), any()) } returns Unit
        }

        @Test
        @Order(1)
        @DisplayName("Get All Recordings Test")
        fun `should return 200 when get all recordings`() {
            val userId = IdGenerator.generateId("usr")

            val first = RecordingFactory.createRecordingEntity(userId = userId, projectId = null)
            val second = RecordingFactory.createRecordingEntity(userId = userId, projectId = null)
            val hasProjectId = RecordingFactory.createRecordingEntity(userId = userId)

            recordingRepository.save(first)
            recordingRepository.save(second)
            recordingRepository.save(hasProjectId)

            val result = get<String>("/recording", userId = userId)
            result.statusCode shouldBe HttpStatus.OK
            JSONObject(result.body).getJSONArray("data").let { data ->
                data.length() shouldBe 2
                data.getJSONObject(0).getString("recordingId") shouldBeIn
                    (listOf(first.recordingId, second.recordingId))
                data.getJSONObject(1).getString("recordingId") shouldBeIn
                    (listOf(first.recordingId, second.recordingId))
            }
        }

        @Test
        @Order(2)
        @DisplayName("Start Recording Upload Test")
        fun `should return 201 when start upload`() {
            val name = faker.funnyName.name()
            val request = RecordingFactory.createUploadRequest(name = name, projectId = null)

            val response = post<String>("/recording", request)
            response.statusCode shouldBe HttpStatus.CREATED
            JSONObject(response.body).getJSONObject("data").let { data ->
                data.get("projectId") shouldBe null
                data.getString("name") shouldBe name
                val recordingId = data.getString("recordingId")
                recordingRepository.findById(recordingId).isPresent shouldBe true
            }
        }

        @Test
        @Order(3)
        @DisplayName("Start Invalid Recording Upload Error Test")
        fun `should return 400 when start recording upload`() {
            // Too big sensor size
            val largeSensors = listOf(RecordingFactory.createSensorRequest(size = 100_000_000L))
            val largeSensorRequest = RecordingFactory.createUploadRequest(sensors = largeSensors)

            val largeSensorResponse = post<String>("/recording", largeSensorRequest)
            largeSensorResponse.statusCode shouldBe HttpStatus.BAD_REQUEST

            // Too big video size
            val videoRequest = RecordingFactory.createUploadRequest(size = 5_000_000_000L)
            val videoResponse = post<String>("/recording", videoRequest)
            videoResponse.statusCode shouldBe HttpStatus.BAD_REQUEST

            // Invalid indices
            val invalidSensors =
                listOf(
                    RecordingFactory.createSensorRequest(index = 0),
                    RecordingFactory.createSensorRequest(index = 0),
                )
            val invalidSensorRequest =
                RecordingFactory.createUploadRequest(sensors = invalidSensors)
            val invalidSensorResponse = post<String>("/recording", invalidSensorRequest)
            invalidSensorResponse.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(4)
        @DisplayName("Start Conflicting Recording Upload Error Test")
        fun `should return 409 when start recording upload`() {
            val name = faker.funnyName.name()
            val userId = IdGenerator.generateId("usr")
            val entity =
                RecordingFactory.createRecordingEntity(
                    userId = userId,
                    name = name,
                    projectId = null,
                )
            recordingRepository.save(entity)

            val request = RecordingFactory.createUploadRequest(name = name, projectId = null)
            val response = post<String>("/recording", request, userId = userId)
            response.statusCode shouldBe HttpStatus.CONFLICT
        }

        @Test
        @Order(5)
        @DisplayName("Complete Recording Upload Test")
        fun `should return 200 when complete upload`() {
            val name = faker.funnyName.name()
            val userId = IdGenerator.generateId("usr")
            val entity =
                RecordingFactory.createRecordingEntity(
                    userId = userId,
                    name = name,
                    projectId = null,
                )
            recordingRepository.save(entity)

            mockMetadata(entity = entity)

            val response =
                put<String>("/recording/${entity.recordingId}/complete", null, userId = userId)
            response.statusCode shouldBe HttpStatus.OK

            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("recordingId") shouldBe entity.recordingId
                data.getString("name") shouldBe name
                data.getString("userId") shouldBe userId
                data.get("projectId") shouldBe null
                data.getString("uploadStatus") shouldBe
                    RecordingEntity.UploadStatus.COMPLETED.toString()
            }
        }

        @Test
        @Order(6)
        @DisplayName("Complete Invalid Recording Upload Error Test")
        fun `should return 404 when complete upload`() {
            val recordingId = "invalidRecordingId"

            val response = put<String>("/recording/$recordingId/complete", null)
            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(7)
        @DisplayName("Update Recording Test")
        fun `should return 200 when update recording`() {
            val initialName = faker.funnyName.name()
            val userId = IdGenerator.generateId("usr")
            val entity =
                RecordingFactory.createRecordingEntity(
                    userId = userId,
                    name = initialName,
                    projectId = null,
                )
            recordingRepository.save(entity)

            val newName = faker.ancient.god()
            val request = RecordingFactory.createUpdateRecordingRequest(name = newName)

            val response = put<String>("/recording/${entity.recordingId}", request, userId = userId)
            response.statusCode shouldBe HttpStatus.OK

            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("name") shouldBe newName
                data.getString("recordingId") shouldBe entity.recordingId
            }
        }

        @Test
        @Order(8)
        @DisplayName("Update Recording Blank Name Error Test")
        fun `should return 400 when update recording`() {
            val userId = IdGenerator.generateId("usr")
            val entity = RecordingFactory.createRecordingEntity(userId = userId, projectId = null)
            recordingRepository.save(entity)

            val request = RecordingFactory.createUpdateRecordingRequest(name = "")

            val response = put<String>("/recording/${entity.recordingId}", request, userId = userId)
            response.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(9)
        @DisplayName("Update Invalid Recording Error Test")
        fun `should return 404 when update recording`() {
            val recordingId = "invalidRecordingId"

            val request = RecordingFactory.createUpdateRecordingRequest()

            val response = put<String>("/recording/$recordingId", request)
            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(10)
        @DisplayName("Delete Recording Test")
        fun `should return 204 when delete recording`() {
            val userId = IdGenerator.generateId("usr")
            val entity = RecordingFactory.createRecordingEntity(userId = userId, projectId = null)
            recordingRepository.save(entity)

            val response =
                delete<String>("/recording/${entity.recordingId}/delete", userId = userId)
            response.statusCode shouldBe HttpStatus.NO_CONTENT
        }

        @Test
        @Order(11)
        @DisplayName("Delete Invalid Recording Error Test")
        fun `should return 404 when delete recording`() {
            val recordingId = "invalidRecordingId"

            val response = delete<String>("/recording/$recordingId/delete")
            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(12)
        @DisplayName("Get Recording Test")
        fun `should return 200 when get recording`() {
            val userId = IdGenerator.generateId("usr")
            val entity =
                RecordingFactory.createRecordingEntity(
                    userId = userId,
                    projectId = null,
                    uploadStatus = RecordingEntity.UploadStatus.COMPLETED,
                )
            recordingRepository.save(entity)

            val response = get<String>("/recording/${entity.recordingId}", userId = userId)
            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("recordingId") shouldBe entity.recordingId
                data.get("projectId") shouldBe null
                data.getString("userId") shouldBe userId
                data.get("videoUrl") shouldNotBe null
            }
        }

        @Test
        @Order(13)
        @DisplayName("Get Invalid Recording Error Test")
        fun `should return 404 when get recording`() {
            val recordingId = "invalidRecordingId"
            val response = get<String>("/recording/$recordingId")
            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(14)
        @DisplayName("Duplicate Recording Test")
        fun `should return 201 when duplicate recording`() {
            val userId = IdGenerator.generateId("usr")
            val entity =
                RecordingFactory.createRecordingEntity(
                    userId = userId,
                    projectId = null,
                    uploadStatus = RecordingEntity.UploadStatus.COMPLETED,
                )
            recordingRepository.save(entity)

            val request =
                RecordingFactory.createDuplicateRecordingRequest(
                    recordingIds = listOf(entity.recordingId),
                    projectId = null,
                )

            val response = post<String>("/recording/duplicate", request, userId = userId)
            response.statusCode shouldBe HttpStatus.CREATED
            JSONObject(response.body).getJSONArray("data").let { data ->
                data.length() shouldBe 1
                val duplicate = data.getJSONObject(0)
                val recordingId =
                    duplicate.getString("recordingId").also { it shouldNotBe entity.recordingId }
                recordingRepository.findById(recordingId).isPresent shouldBe true
                duplicate.get("projectId") shouldBe null
                duplicate.getString("userId") shouldBe userId
            }
        }

        @Test
        @Order(15)
        @DisplayName("Duplicate Recording Bad Request Error Test")
        fun `should return 400 when duplicate recording`() {
            val request =
                RecordingFactory.createDuplicateRecordingRequest(recordingIds = listOf(""))
            val response = post<String>("/recording/duplicate", request)
            response.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(16)
        @DisplayName("Duplicate Recording Invalid Project Error Test")
        fun `should return 404 when duplicate recording`() {
            val projectId = IdGenerator.generateId("prj")
            val request = RecordingFactory.createDuplicateRecordingRequest(projectId = projectId)
            val response = post<String>("/recording/duplicate", request)
            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }
    }
}

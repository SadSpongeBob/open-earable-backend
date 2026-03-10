package com.openearable.api.recording.application.service

import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.factories.ProjectFactory
import com.openearable.api.factories.RecordingFactory
import com.openearable.api.infrastructure.BaseServiceTest
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.recording.model.http.DuplicateRecordingRequest
import com.openearable.api.recording.model.http.UpdateRecordingRequest
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.storage.model.dto.FileMetadata
import com.openearable.api.storage.model.dto.PresignedPut
import com.openearable.api.storage.model.utils.S3KeyFactory
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import java.util.*
import org.junit.jupiter.api.ClassOrderer
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestClassOrder
import org.junit.jupiter.api.TestMethodOrder

@TestClassOrder(ClassOrderer.OrderAnnotation::class)
@DisplayName("Recording Service Unit Tests")
class RecordingServiceTest : BaseServiceTest() {
    private val storageClient = mockk<StorageClient>()
    private val recordingRepository = mockk<RecordingRepository>()
    private val projectRepository = mockk<ProjectRepository>()

    private val recordingService =
        RecordingService(storageClient, recordingRepository, projectRepository)

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(1)
    @DisplayName("Start Recording Upload Tests")
    inner class StartUploadTests {
        private fun setupSuccessfulUploadMocks(userId: String) {
            val project = ProjectFactory.createProjectEntity(ownerId = userId)
            every { projectRepository.findById(any()) } returns Optional.of(project)

            every { projectRepository.save(any()) } answers { firstArg() }

            every { recordingRepository.existsByNameAndProjectId(any(), any()) } returns false
            every {
                recordingRepository.existsByNameAndUserIdAndProjectIdIsNull(any(), any())
            } returns false
            every { storageClient.generatePutUrl(any(), any()) } answers
                {
                    val key = firstArg<String>()
                    val contentType = secondArg<RecordingEntity.ContentType>()

                    PresignedPut(
                        url = "https://example.com/upload",
                        requiredHeaders = mapOf("Content-Type" to contentType.mime),
                        key = key,
                    )
                }
            every { recordingRepository.save(any()) } answers { firstArg() }
        }

        @Test
        @Order(1)
        @DisplayName("Should successfully upload recording")
        fun `should return recording when upload`() {
            val userId = IdGenerator.generateId("usr")
            setupSuccessfulUploadMocks(userId = userId)

            val name = faker.funnyName.name()
            val sensors =
                listOf(
                    RecordingFactory.createSensorRequest(index = 0),
                    RecordingFactory.createSensorRequest(index = 1),
                )
            val request =
                RecordingFactory.createUploadRequest(
                    name = name,
                    projectId = null,
                    sensors = sensors,
                    thumbnailContent = RecordingEntity.ContentType.JPEG,
                )

            val result = recordingService.startUpload(request, userId)
            result.isRight() shouldBe true
            val response = result.getOrNull()
            response shouldNotBe null
            response!!.projectId shouldBe null
            response.name shouldBe name
            response.sensorUploads.size shouldBe 2
            response.thumbnailUpload shouldNotBe null

            verify(exactly = 0) { projectRepository.findById(any()) }
            verify(exactly = 1) {
                recordingRepository.existsByNameAndUserIdAndProjectIdIsNull(name, userId)
            }
            verify(exactly = 4) { storageClient.generatePutUrl(any(), any()) }
            verify(exactly = 1) { recordingRepository.save(any()) }
        }

        @Test
        @Order(2)
        @DisplayName("Should successfully upload recording without sensor")
        fun `should return recording when upload without sensor`() {
            val userId = IdGenerator.generateId("usr")
            setupSuccessfulUploadMocks(userId = userId)

            val request =
                RecordingFactory.createUploadRequest(
                    projectId = null,
                    sensors = emptyList(),
                    thumbnailContent = RecordingEntity.ContentType.JPEG,
                )

            val result = recordingService.startUpload(request, userId)
            result.isRight() shouldBe true
            val response = result.getOrNull()
            response shouldNotBe null
            response!!.sensorUploads.size shouldBe 0

            verify(exactly = 2) { storageClient.generatePutUrl(any(), any()) }
            verify(exactly = 1) { recordingRepository.save(any()) }
        }

        @Test
        @Order(3)
        @DisplayName("Should successfully upload recording without thumbnail")
        fun `should return recording when upload without thumbnail`() {
            val userId = IdGenerator.generateId("usr")
            setupSuccessfulUploadMocks(userId = userId)

            val request =
                RecordingFactory.createUploadRequest(
                    projectId = null,
                    sensors = emptyList(),
                    thumbnailContent = null,
                )

            val result = recordingService.startUpload(request, userId)
            result.isRight() shouldBe true
            val response = result.getOrNull()
            response shouldNotBe null
            response!!.thumbnailUpload shouldBe null

            verify(exactly = 1) { storageClient.generatePutUrl(any(), any()) }
            verify(exactly = 1) { recordingRepository.save(any()) }
        }

        @Test
        @Order(4)
        @DisplayName("Should successfully upload recording with project")
        fun `should return recording when upload with project`() {
            val userId = IdGenerator.generateId("usr")
            setupSuccessfulUploadMocks(userId = userId)

            val projectId = IdGenerator.generateId("prj")

            val name = faker.funnyName.name()
            val sensors =
                listOf(
                    RecordingFactory.createSensorRequest(index = 0),
                    RecordingFactory.createSensorRequest(index = 1),
                )
            val request =
                RecordingFactory.createUploadRequest(
                    name = name,
                    projectId = projectId,
                    sensors = sensors,
                    thumbnailContent = RecordingEntity.ContentType.JPEG,
                )

            val result = recordingService.startUpload(request, userId)
            result.isRight() shouldBe true
            val response = result.getOrNull()
            response shouldNotBe null
            response!!.projectId shouldBe projectId
            response.name shouldBe name
            response.sensorUploads.size shouldBe 2
            response.thumbnailUpload shouldNotBe null

            verify(exactly = 1) { projectRepository.findById(any()) }
            verify(exactly = 1) { recordingRepository.existsByNameAndProjectId(name, projectId) }
            verify(exactly = 4) { storageClient.generatePutUrl(any(), any()) }
            verify(exactly = 1) { projectRepository.save(any()) }
            verify(exactly = 1) { recordingRepository.save(any()) }
        }

        @Test
        @Order(5)
        @DisplayName("Should error when upload conflicting recording")
        fun `should return error when upload conflict`() {
            val userId = IdGenerator.generateId("usr")
            val name = faker.funnyName.name()

            every {
                recordingRepository.existsByNameAndUserIdAndProjectIdIsNull(name, userId)
            } returns true
            val request = RecordingFactory.createUploadRequest(name = name, projectId = null)

            val result = recordingService.startUpload(request, userId)
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.ConflictError>()

            verify(exactly = 1) {
                recordingRepository.existsByNameAndUserIdAndProjectIdIsNull(name, userId)
            }
            verify(exactly = 0) { storageClient.generatePutUrl(any(), any()) }
            verify(exactly = 0) { recordingRepository.save(any()) }
        }

        @Test
        @Order(6)
        @DisplayName("Should error when storage client fails")
        fun `should return error when storage client fails`() {
            val userId = IdGenerator.generateId("usr")

            every {
                recordingRepository.existsByNameAndUserIdAndProjectIdIsNull(any(), any())
            } returns false
            every { storageClient.generatePutUrl(any(), any()) } throws
                RuntimeException("Presign Failed")

            val request = RecordingFactory.createUploadRequest(projectId = null)

            val result = recordingService.startUpload(request, userId)
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()

            verify(exactly = 1) { storageClient.generatePutUrl(any(), any()) }
            verify(exactly = 0) { recordingRepository.save(any()) }
        }

        @Test
        @Order(7)
        @DisplayName("Should error when project not found")
        fun `should return error when project not found`() {
            val projectId = "invalidProjectId"

            every { projectRepository.findById(projectId) } returns Optional.empty()

            val request = RecordingFactory.createUploadRequest(projectId = projectId)
            val result = recordingService.startUpload(request, IdGenerator.generateId("usr"))
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()
            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 0) { recordingRepository.existsByNameAndProjectId(any(), any()) }
            verify(exactly = 0) { projectRepository.save(any()) }
            verify(exactly = 0) { storageClient.generatePutUrl(any(), any()) }
            verify(exactly = 0) { recordingRepository.save(any()) }
        }

        @Test
        @Order(8)
        @DisplayName("Should error when upload conflicting recording with project")
        fun `should return error when upload conflict with project`() {
            val name = faker.funnyName.name()
            val userId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")

            setupSuccessfulUploadMocks(userId = userId)
            every { recordingRepository.existsByNameAndProjectId(name, projectId) } returns true

            val request = RecordingFactory.createUploadRequest(name = name, projectId = projectId)
            val result = recordingService.startUpload(request, userId)
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.ConflictError>()
            verify(exactly = 1) { recordingRepository.existsByNameAndProjectId(any(), any()) }
            verify(exactly = 0) { projectRepository.save(any()) }
            verify(exactly = 0) { storageClient.generatePutUrl(any(), any()) }
            verify(exactly = 0) { recordingRepository.save(any()) }
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(2)
    @DisplayName("Complete Recording Upload Tests")
    inner class CompleteUploadTests {
        private fun setupSuccessfulUploadMocks(recording: RecordingEntity) {
            every { recordingRepository.findById(recording.recordingId) } returns
                Optional.of(recording)
            every { storageClient.getFileMetadata(recording.video.key) } returns
                FileMetadata(
                    contentType = recording.video.contentType.mime,
                    sizeBytes = recording.video.sizeBytes,
                )
            recording.sensors.forEach { sensor ->
                every { storageClient.getFileMetadata(sensor.file.key) } returns
                    FileMetadata(
                        contentType = sensor.file.contentType.mime,
                        sizeBytes = sensor.file.sizeBytes,
                    )
            }
            every { storageClient.generateGetUrl(any()) } returns "https://example.com/upload"
            every { recordingRepository.save(any()) } answers { firstArg() }
        }

        @Test
        @Order(1)
        @DisplayName("Should successfully complete upload")
        fun `should return recording when complete upload`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    sensors =
                        listOf(
                            RecordingFactory.createSensor(
                                recordingId = recordingId,
                                userId = userId,
                                index = 0,
                            ),
                            RecordingFactory.createSensor(
                                recordingId = recordingId,
                                userId = userId,
                                index = 1,
                            ),
                        ),
                    uploadStatus = RecordingEntity.UploadStatus.PENDING,
                    thumbnailKey = S3KeyFactory.imageKey(userId, "thumbnail"),
                )

            setupSuccessfulUploadMocks(recording = recording)

            val result = recordingService.completeUpload(recordingId, userId)
            result.isRight() shouldBe true
            val response = result.getOrNull()
            response!!.recordingId shouldBe recordingId
            response.userId shouldBe userId
            response.uploadStatus shouldBe RecordingEntity.UploadStatus.COMPLETED

            verify(exactly = 1) { recordingRepository.findById(any()) }
            verify(exactly = 3) { storageClient.getFileMetadata(any()) }
            verify(exactly = 1) { storageClient.generateGetUrl(any()) }
            verify(exactly = 1) { recordingRepository.save(any()) }
        }

        @Test
        @Order(2)
        @DisplayName("Should successfully complete upload without sensor")
        fun `should return recording when complete upload without sensor`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    sensors = emptyList(),
                    uploadStatus = RecordingEntity.UploadStatus.PENDING,
                    thumbnailKey = S3KeyFactory.imageKey(userId, "thumbnail"),
                )

            setupSuccessfulUploadMocks(recording = recording)

            val result = recordingService.completeUpload(recordingId, userId)
            result.isRight() shouldBe true
            val response = result.getOrNull()
            response!!.uploadStatus shouldBe RecordingEntity.UploadStatus.COMPLETED

            verify(exactly = 1) { storageClient.getFileMetadata(any()) }
        }

        @Test
        @Order(3)
        @DisplayName("Should successfully complete upload without thumbnail")
        fun `should return recording when complete upload without thumbnail`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    sensors = emptyList(),
                    uploadStatus = RecordingEntity.UploadStatus.PENDING,
                    thumbnailKey = null,
                )

            setupSuccessfulUploadMocks(recording = recording)

            val result = recordingService.completeUpload(recordingId, userId)
            result.isRight() shouldBe true
            val response = result.getOrNull()
            response!!.uploadStatus shouldBe RecordingEntity.UploadStatus.COMPLETED

            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(4)
        @DisplayName("Should error when complete invalid upload")
        fun `should return error when complete invalid upload`() {
            val recordingId = "invalidRecordingId"

            every { recordingRepository.findById(recordingId) } returns Optional.empty()

            val result = recordingService.completeUpload(recordingId, IdGenerator.generateId("usr"))
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 0) { storageClient.getFileMetadata(any()) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
            verify(exactly = 0) { recordingRepository.save(any()) }
        }

        @Test
        @Order(5)
        @DisplayName("Should error when complete invalid user")
        fun `should return error when complete invalid user`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = IdGenerator.generateId("usr"),
                )

            every { recordingRepository.findById(recordingId) } returns Optional.of(recording)

            val result = recordingService.completeUpload(recordingId, userId)
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()

            verify(exactly = 0) { storageClient.getFileMetadata(any()) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
            verify(exactly = 0) { recordingRepository.save(any()) }
        }

        @Test
        @Order(6)
        @DisplayName("Should error when complete incomplete video")
        fun `should return error when complete incomplete video`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    uploadStatus = RecordingEntity.UploadStatus.PENDING,
                )

            every { recordingRepository.findById(recordingId) } returns Optional.of(recording)
            every { storageClient.getFileMetadata(recording.video.key) } returns
                FileMetadata(contentType = recording.video.contentType.mime, sizeBytes = 0)
            every { recordingRepository.save(any()) } returns recording

            val result = recordingService.completeUpload(recordingId, userId)
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.BadRequestError>()

            verify(exactly = 1) { storageClient.getFileMetadata(any()) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
            verify(exactly = 1) { recordingRepository.save(any()) }
        }

        @Test
        @Order(7)
        @DisplayName("Should error when complete incomplete sensor")
        fun `should return error when complete incomplete sensor`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            val sensor =
                RecordingFactory.createSensor(recordingId = recordingId, userId = userId, index = 0)
            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    sensors = listOf(sensor),
                    uploadStatus = RecordingEntity.UploadStatus.PENDING,
                )

            every { recordingRepository.findById(recordingId) } returns Optional.of(recording)
            every { storageClient.getFileMetadata(recording.video.key) } returns
                FileMetadata(
                    contentType = recording.video.contentType.mime,
                    sizeBytes = recording.video.sizeBytes,
                )
            every { storageClient.getFileMetadata(sensor.file.key) } returns
                FileMetadata(contentType = sensor.file.contentType.mime, sizeBytes = 0)
            every { recordingRepository.save(any()) } returns recording

            val result = recordingService.completeUpload(recordingId, userId)
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.BadRequestError>()

            verify(exactly = 2) { storageClient.getFileMetadata(any()) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
            verify(exactly = 1) { recordingRepository.save(any()) }
        }

        @Test
        @Order(8)
        @DisplayName("Should error when storage client fails")
        fun `should return error when storage client fails`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    uploadStatus = RecordingEntity.UploadStatus.PENDING,
                )
            setupSuccessfulUploadMocks(recording = recording)
            every { storageClient.generateGetUrl(any()) } throws
                RuntimeException("Get-URL generation failed")

            val result = recordingService.completeUpload(recordingId, userId)
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(3)
    @DisplayName("Update Recording Tests")
    inner class UpdateRecordingTests {
        private fun setupSuccessfulUploadMocks(recording: RecordingEntity) {
            every { recordingRepository.findById(recording.recordingId) } returns
                Optional.of(recording)

            recording.projectId?.let {
                every { projectRepository.findById(it) } returns
                    Optional.of(
                        ProjectFactory.createProjectEntity(
                            projectId = it,
                            ownerId = recording.userId,
                            recordingIds = listOf(recording.recordingId),
                        )
                    )
            }

            every { recordingRepository.findAllByUserId(any()) } returns listOf(recording)
            every { storageClient.generateGetUrl(any()) } returns "https://example.com/upload"
            every { recordingRepository.save(any()) } answers { firstArg() }
        }

        @Test
        @Order(1)
        @DisplayName("Should update a personal recording")
        fun `should successfully update personal recording`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")
            val newName = faker.funnyName.name()

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    name = faker.gameOfThrones.toString(),
                    projectId = null,
                )

            setupSuccessfulUploadMocks(recording)

            val request = RecordingFactory.createUpdateRecordingRequest(name = newName)

            val result = recordingService.updateRecording(recordingId, request, userId)

            result.isRight() shouldBe true
            val response = result.getOrNull()
            response!!.name shouldBe newName

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 1) { recordingRepository.findAllByUserId(userId) }
            verify(exactly = 1) {
                recordingRepository.save(
                    match {
                        it.recordingId == recordingId && it.name == newName && it.userId == userId
                    }
                )
            }
            verify(exactly = 1) { storageClient.generateGetUrl(recording.thumbnailKey!!) }
        }

        @Test
        @Order(2)
        @DisplayName("Should update a project recording when user has write access")
        fun `should successfully update project recording when user has write access`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")
            val projectId = IdGenerator.generateId("prj")
            val newName = faker.funnyName.name()

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    name = faker.gameOfThrones.toString(),
                    projectId = projectId,
                )

            setupSuccessfulUploadMocks(recording)

            val request = RecordingFactory.createUpdateRecordingRequest(name = newName)

            val result = recordingService.updateRecording(recordingId, request, userId)

            result.isRight() shouldBe true
            val response = result.getOrNull()
            response!!.name shouldBe newName

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 1) { recordingRepository.findAllByUserId(userId) }
            verify(exactly = 1) {
                recordingRepository.save(
                    match {
                        it.recordingId == recordingId &&
                            it.projectId == projectId &&
                            it.name == newName
                    }
                )
            }
            verify(exactly = 1) { storageClient.generateGetUrl(recording.thumbnailKey!!) }
        }

        @Test
        @Order(3)
        @DisplayName("Should error when recording not found")
        fun `should return error  when recording not found`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            every { recordingRepository.findById(recordingId) } returns Optional.empty()

            val request = RecordingFactory.createUpdateRecordingRequest()

            val result = recordingService.updateRecording(recordingId, request, userId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 0) { recordingRepository.findAllByUserId(any()) }
            verify(exactly = 0) { recordingRepository.save(any()) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(4)
        @DisplayName("Should error when user does not own recording")
        fun `should return error when user does not own recording`() {
            val ownerId = IdGenerator.generateId("usr")
            val requestingUserId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = ownerId,
                    projectId = null,
                )

            every { recordingRepository.findById(recordingId) } returns Optional.of(recording)

            val request = RecordingFactory.createUpdateRecordingRequest()

            val result = recordingService.updateRecording(recordingId, request, requestingUserId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 0) { recordingRepository.findAllByUserId(any()) }
            verify(exactly = 0) { recordingRepository.save(any()) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(5)
        @DisplayName("Should error when personal recording conflicting name")
        fun `should return error when personal recording conflicting name`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")
            val duplicateRecordingId = IdGenerator.generateId("rcd")
            val duplicateName = faker.funnyName.name()

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    name = faker.gameOfThrones.toString(),
                    projectId = null,
                )

            val duplicateRecording =
                RecordingFactory.createRecordingEntity(
                    recordingId = duplicateRecordingId,
                    userId = userId,
                    name = duplicateName,
                    projectId = null,
                )

            every { recordingRepository.findById(recordingId) } returns Optional.of(recording)
            every { recordingRepository.findAllByUserId(userId) } returns
                listOf(recording, duplicateRecording)

            val request = UpdateRecordingRequest(name = duplicateName)

            val result = recordingService.updateRecording(recordingId, request, userId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.ConflictError>()

            verify(exactly = 1) { recordingRepository.findAllByUserId(userId) }
            verify(exactly = 0) { recordingRepository.save(any()) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(6)
        @DisplayName("Should error when user does not have write access to project recording")
        fun `should return error when user does not have write access to project recording`() {
            val ownerId = IdGenerator.generateId("usr")
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")
            val projectId = IdGenerator.generateId("prj")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = ownerId,
                    name = faker.gameOfThrones.toString(),
                    projectId = projectId,
                )

            every { recordingRepository.findById(recordingId) } returns Optional.of(recording)
            every { projectRepository.findById(projectId) } returns
                Optional.of(
                    ProjectFactory.createProjectEntity(
                        projectId = projectId,
                        ownerId = ownerId,
                        recordingIds = listOf(recordingId),
                        users =
                            listOf(
                                ProjectFactory.createProjectUser(
                                    userId = userId,
                                    role = ProjectEntity.ProjectRole.VIEWER,
                                )
                            ),
                    )
                )

            val request = RecordingFactory.createUpdateRecordingRequest()

            val result = recordingService.updateRecording(recordingId, request, userId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()

            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 0) { recordingRepository.findAllByUserId(any()) }
            verify(exactly = 0) { recordingRepository.save(any()) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(7)
        @DisplayName("Should error when recording name already exists in project")
        fun `should return error when recording name already exists in project`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")
            val duplicateRecordingId = IdGenerator.generateId("rcd")
            val projectId = IdGenerator.generateId("prj")
            val duplicateName = faker.funnyName.name()

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    name = faker.gameOfThrones.toString(),
                    projectId = projectId,
                )

            val duplicateRecording =
                RecordingFactory.createRecordingEntity(
                    recordingId = duplicateRecordingId,
                    userId = userId,
                    name = duplicateName,
                    projectId = projectId,
                )

            every { recordingRepository.findById(recordingId) } returns Optional.of(recording)
            every { projectRepository.findById(projectId) } returns
                Optional.of(
                    ProjectFactory.createProjectEntity(
                        projectId = projectId,
                        ownerId = userId,
                        recordingIds = listOf(recordingId, duplicateRecordingId),
                    )
                )
            every { recordingRepository.findAllByUserId(userId) } returns
                listOf(recording, duplicateRecording)

            val request = RecordingFactory.createUpdateRecordingRequest(name = duplicateName)

            val result = recordingService.updateRecording(recordingId, request, userId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.ConflictError>()

            verify(exactly = 1) { recordingRepository.findAllByUserId(userId) }
            verify(exactly = 0) { recordingRepository.save(any()) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(8)
        @DisplayName("should update when recording keeps name")
        fun `should update when recording keeps name`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")
            val sameName = faker.animal.name()

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    name = sameName,
                    projectId = null,
                )

            setupSuccessfulUploadMocks(recording)

            val request = RecordingFactory.createUpdateRecordingRequest(name = sameName)

            val result = recordingService.updateRecording(recordingId, request, userId)

            result.isRight() shouldBe true
            result.getOrNull()!!.name shouldBe sameName

            verify(exactly = 1) { recordingRepository.save(any()) }
        }

        @Test
        @Order(9)
        @DisplayName("Should return without thumbnail when no thumbnail")
        fun `should return without thumbnail when no thumbnail`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")
            val newName = faker.animal.name()

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    name = faker.gameOfThrones.toString(),
                    projectId = null,
                    thumbnailKey = null,
                )

            every { recordingRepository.findById(recordingId) } returns Optional.of(recording)
            every { recordingRepository.findAllByUserId(userId) } returns listOf(recording)
            every { recordingRepository.save(any()) } answers { firstArg() }

            val request = UpdateRecordingRequest(name = newName)

            val result = recordingService.updateRecording(recordingId, request, userId)

            result.isRight() shouldBe true
            result.getOrNull()!!.name shouldBe newName

            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(10)
        @DisplayName("Should error when repository fails")
        fun `should return error when repository fails`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            every { recordingRepository.findById(recordingId) } throws
                RuntimeException("database failure")

            val request = RecordingFactory.createUpdateRecordingRequest()

            val result = recordingService.updateRecording(recordingId, request, userId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 0) { recordingRepository.save(any()) }
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(4)
    @DisplayName("Get All Recordings Tests")
    inner class GetAllRecordingsTest {
        @Test
        @Order(1)
        @DisplayName("Should return all personal recordings for user")
        fun `should return all personal recordings for user`() {
            val userId = IdGenerator.generateId("usr")

            val personalRecording1 =
                RecordingFactory.createRecordingEntity(userId = userId, projectId = null)

            val personalRecording2 =
                RecordingFactory.createRecordingEntity(userId = userId, projectId = null)

            val projectRecording =
                RecordingFactory.createRecordingEntity(
                    userId = userId,
                    projectId = IdGenerator.generateId("prj"),
                )

            every { recordingRepository.findAllByUserId(userId) } returns
                listOf(personalRecording1, personalRecording2, projectRecording)
            every { storageClient.generateGetUrl(any()) } returns "https://example.com/get"

            val result = recordingService.getAllRecordings(userId)

            result.isRight() shouldBe true
            val response = result.getOrNull()
            response!!.size shouldBe 2
            response.map { it.recordingId } shouldContainExactlyInAnyOrder
                listOf(personalRecording1.recordingId, personalRecording2.recordingId)

            verify(exactly = 1) { recordingRepository.findAllByUserId(userId) }
            verify(exactly = 2) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(2)
        @DisplayName("Should return empty list when user has no recordings")
        fun `should return empty list when user has no recordings`() {
            val userId = IdGenerator.generateId("usr")

            every { recordingRepository.findAllByUserId(userId) } returns emptyList()

            val result = recordingService.getAllRecordings(userId)

            result.isRight() shouldBe true
            result.getOrNull() shouldBe emptyList()

            verify(exactly = 1) { recordingRepository.findAllByUserId(userId) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(3)
        @DisplayName("Should return empty list when user only has project recordings")
        fun `should return empty list when user only has project recordings`() {
            val userId = IdGenerator.generateId("usr")

            val projectRecording1 =
                RecordingFactory.createRecordingEntity(
                    userId = userId,
                    projectId = IdGenerator.generateId("prj"),
                )

            val projectRecording2 =
                RecordingFactory.createRecordingEntity(
                    userId = userId,
                    projectId = IdGenerator.generateId("prj"),
                )

            every { recordingRepository.findAllByUserId(userId) } returns
                listOf(projectRecording1, projectRecording2)

            val result = recordingService.getAllRecordings(userId)

            result.isRight() shouldBe true
            result.getOrNull() shouldBe emptyList()

            verify(exactly = 1) { recordingRepository.findAllByUserId(userId) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(4)
        @DisplayName("Should generate thumbnail URL only for recordings with thumbnail")
        fun `should generate url thumbnail only for recordings with thumbnail`() {
            val userId = IdGenerator.generateId("usr")

            val recordingWithThumbnail =
                RecordingFactory.createRecordingEntity(
                    userId = userId,
                    projectId = null,
                    thumbnailKey = S3KeyFactory.imageKey(userId, "thumbnail"),
                )

            val recordingWithoutThumbnail =
                RecordingFactory.createRecordingEntity(
                    userId = userId,
                    projectId = null,
                    thumbnailKey = null,
                )

            every { recordingRepository.findAllByUserId(userId) } returns
                listOf(recordingWithThumbnail, recordingWithoutThumbnail)
            every { storageClient.generateGetUrl(recordingWithThumbnail.thumbnailKey!!) } returns
                "https://example.com/get"

            val result = recordingService.getAllRecordings(userId)

            result.isRight() shouldBe true
            val response = result.getOrNull()
            response!!.size shouldBe 2

            verify(exactly = 1) { recordingRepository.findAllByUserId(userId) }
            verify(exactly = 1) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(5)
        @DisplayName("Should error when repository fails")
        fun `should return error when repository fails`() {
            val userId = IdGenerator.generateId("usr")

            every { recordingRepository.findAllByUserId(userId) } throws
                RuntimeException("database failure")

            val result = recordingService.getAllRecordings(userId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()

            verify(exactly = 1) { recordingRepository.findAllByUserId(userId) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(5)
    @DisplayName("Delete Recording Tests")
    inner class DeleteRecordingTest {
        @Test
        @Order(1)
        @DisplayName("Should successfully delete recording")
        fun `should successfully delete recording`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            val sensor1 =
                RecordingFactory.createSensor(recordingId = recordingId, userId = userId, index = 0)
            val sensor2 =
                RecordingFactory.createSensor(recordingId = recordingId, userId = userId, index = 1)

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    projectId = null,
                    sensors = listOf(sensor1, sensor2),
                    thumbnailKey = S3KeyFactory.imageKey(userId, "thumbnail"),
                )

            every { recordingRepository.findById(recordingId) } returns Optional.of(recording)
            every { storageClient.deleteFile(any()) } returns Unit
            every { recordingRepository.delete(recording) } returns Unit

            val result = recordingService.deleteRecording(recordingId, userId)

            result.isRight() shouldBe true

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 1) { storageClient.deleteFile(recording.video.key) }
            verify(exactly = 1) { storageClient.deleteFile(sensor1.file.key) }
            verify(exactly = 1) { storageClient.deleteFile(sensor2.file.key) }
            verify(exactly = 1) { storageClient.deleteFile(recording.thumbnailKey!!) }
            verify(exactly = 1) { recordingRepository.delete(recording) }
            verify(exactly = 0) { projectRepository.findById(any()) }
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @Order(2)
        @DisplayName("Should successfully delete recording without sensors or thumbnail")
        fun `should successfully delete recording without sensors or thumbnail`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    projectId = null,
                    sensors = emptyList(),
                    thumbnailKey = null,
                )

            every { recordingRepository.findById(recordingId) } returns Optional.of(recording)
            every { storageClient.deleteFile(any()) } returns Unit
            every { recordingRepository.delete(recording) } returns Unit

            val result = recordingService.deleteRecording(recordingId, userId)

            result.isRight() shouldBe true

            verify(exactly = 1) { storageClient.deleteFile(recording.video.key) }
            verify(exactly = 0) { storageClient.deleteFile(match { it != recording.video.key }) }
            verify(exactly = 1) { recordingRepository.delete(recording) }
        }

        @Test
        @Order(3)
        @DisplayName("Should successfully delete project recording when user has write access")
        fun `should successfully delete project recording when user has write access`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")
            val projectId = IdGenerator.generateId("prj")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    projectId = projectId,
                    sensors = emptyList(),
                )

            val project =
                ProjectFactory.createProjectEntity(
                    projectId = projectId,
                    ownerId = userId,
                    recordingIds = listOf(recordingId, IdGenerator.generateId("rcd")),
                )

            every { recordingRepository.findById(recordingId) } returns Optional.of(recording)
            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { projectRepository.save(any()) } answers { firstArg() }
            every { storageClient.deleteFile(any()) } returns Unit
            every { recordingRepository.delete(recording) } returns Unit

            val result = recordingService.deleteRecording(recordingId, userId)

            result.isRight() shouldBe true
            project.recordingIds.contains(recordingId) shouldBe false

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 1) {
                projectRepository.save(
                    match { it.projectId == projectId && !it.recordingIds.contains(recordingId) }
                )
            }
            verify(exactly = 1) { storageClient.deleteFile(recording.video.key) }
            verify(exactly = 1) { storageClient.deleteFile(recording.thumbnailKey!!) }
            verify(exactly = 1) { recordingRepository.delete(recording) }
        }

        @Test
        @Order(4)
        @DisplayName("Should error when recording not found")
        fun `should return error when recording not found`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            every { recordingRepository.findById(recordingId) } returns Optional.empty()

            val result = recordingService.deleteRecording(recordingId, userId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 0) { projectRepository.findById(any()) }
            verify(exactly = 0) { storageClient.deleteFile(any()) }
            verify(exactly = 0) { recordingRepository.delete(any()) }
        }

        @Test
        @Order(5)
        @DisplayName("Should error when user does not own recording")
        fun `should return error when user does not own recording`() {
            val ownerId = IdGenerator.generateId("usr")
            val requestingUserId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = ownerId,
                    projectId = null,
                )

            every { recordingRepository.findById(recordingId) } returns Optional.of(recording)

            val result = recordingService.deleteRecording(recordingId, requestingUserId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 0) { projectRepository.findById(any()) }
            verify(exactly = 0) { storageClient.deleteFile(any()) }
            verify(exactly = 0) { recordingRepository.delete(any()) }
        }

        @Test
        @Order(6)
        @DisplayName("Should error when user does not have write access to project recording")
        fun `should return error when user does not have write access to project recording`() {
            val ownerId = IdGenerator.generateId("usr")
            val requestingUserId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")
            val projectId = IdGenerator.generateId("prj")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = ownerId,
                    projectId = projectId,
                )

            val project =
                ProjectFactory.createProjectEntity(
                    projectId = projectId,
                    ownerId = ownerId,
                    recordingIds = listOf(recordingId),
                    users =
                        listOf(
                            ProjectFactory.createProjectUser(
                                userId = requestingUserId,
                                role = ProjectEntity.ProjectRole.VIEWER,
                            )
                        ),
                )

            every { recordingRepository.findById(recordingId) } returns Optional.of(recording)
            every { projectRepository.findById(projectId) } returns Optional.of(project)

            val result = recordingService.deleteRecording(recordingId, requestingUserId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()

            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 0) { projectRepository.save(any()) }
            verify(exactly = 0) { storageClient.deleteFile(any()) }
            verify(exactly = 0) { recordingRepository.delete(any()) }
        }

        @Test
        @Order(8)
        @DisplayName("Should error when repository fails")
        fun `should return error when repository fails`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            every { recordingRepository.findById(recordingId) } throws
                RuntimeException("database failure")

            val result = recordingService.deleteRecording(recordingId, userId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 0) { storageClient.deleteFile(any()) }
            verify(exactly = 0) { recordingRepository.delete(any()) }
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(6)
    @DisplayName("Get Recording Tests")
    inner class GetRecordingTest {
        private fun setupSuccessfulGetRecordingMocks(
            recording: RecordingEntity,
            userId: String = recording.userId,
        ) {
            every { recordingRepository.findById(recording.recordingId) } returns
                Optional.of(recording)

            recording.projectId?.let {
                every { projectRepository.findById(it) } returns
                    Optional.of(
                        ProjectFactory.createProjectEntity(
                            projectId = it,
                            ownerId = IdGenerator.generateId("usr"),
                            recordingIds = listOf(recording.recordingId),
                            users =
                                listOf(
                                    ProjectFactory.createProjectUser(
                                        userId = userId,
                                        role = ProjectEntity.ProjectRole.VIEWER,
                                    )
                                ),
                        )
                    )
            }

            every { storageClient.generateGetUrl(any()) } returns "https://example.com/video"

            recording.sensors.forEachIndexed { index, sensor ->
                every { storageClient.generateGetUrl(sensor.file.key) } returns
                    "https://example.com/sensor-${index + 1}"
            }
        }

        @Test
        @Order(1)
        @DisplayName("Should successfully get recording for owner")
        fun `should return recording for owner`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            val sensor1 =
                RecordingFactory.createSensor(recordingId = recordingId, userId = userId, index = 0)
            val sensor2 =
                RecordingFactory.createSensor(recordingId = recordingId, userId = userId, index = 1)

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    projectId = null,
                    sensors = listOf(sensor1, sensor2),
                )

            setupSuccessfulGetRecordingMocks(recording)

            val result = recordingService.getRecording(recordingId, userId)

            result.isRight() shouldBe true
            val response = result.getOrNull()
            response!!.recordingId shouldBe recordingId
            response.sensors.size shouldBe 2

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 1) { storageClient.generateGetUrl(recording.video.key) }
            verify(exactly = 1) { storageClient.generateGetUrl(sensor1.file.key) }
            verify(exactly = 1) { storageClient.generateGetUrl(sensor2.file.key) }
            verify(exactly = 0) { projectRepository.findById(any()) }
        }

        @Test
        @Order(2)
        @DisplayName("Should successfully get recording when user has view access")
        fun `should successfully return recording when user has view access`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")
            val projectId = IdGenerator.generateId("prj")

            val sensor =
                RecordingFactory.createSensor(recordingId = recordingId, userId = userId, index = 0)

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    projectId = projectId,
                    sensors = listOf(sensor),
                )

            setupSuccessfulGetRecordingMocks(recording, userId = userId)

            val result = recordingService.getRecording(recordingId, userId)

            result.isRight() shouldBe true
            val response = result.getOrNull()
            response!!.recordingId shouldBe recordingId
            response.sensors.size shouldBe 1

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 1) { storageClient.generateGetUrl(recording.video.key) }
            verify(exactly = 1) { storageClient.generateGetUrl(sensor.file.key) }
        }

        @Test
        @Order(3)
        @DisplayName("Should error when recording not found")
        fun `should return error when recording not found`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            every { recordingRepository.findById(recordingId) } returns Optional.empty()

            val result = recordingService.getRecording(recordingId, userId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
            verify(exactly = 0) { projectRepository.findById(any()) }
        }

        @Test
        @Order(4)
        @DisplayName("Should error when user doesn't own recording")
        fun `should return error when user doesn't own recording`() {
            val ownerId = IdGenerator.generateId("usr")
            val requestingUserId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = ownerId,
                    projectId = null,
                )

            every { recordingRepository.findById(recordingId) } returns Optional.of(recording)

            val result = recordingService.getRecording(recordingId, requestingUserId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
            verify(exactly = 0) { projectRepository.findById(any()) }
        }

        @Test
        @Order(5)
        @DisplayName("Should error when user does not have project view access")
        fun `should return error when user does not have project view access`() {
            val ownerId = IdGenerator.generateId("usr")
            val requestingUserId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")
            val projectId = IdGenerator.generateId("prj")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = ownerId,
                    projectId = projectId,
                )

            val project =
                ProjectFactory.createProjectEntity(
                    projectId = projectId,
                    ownerId = ownerId,
                    recordingIds = listOf(recordingId),
                    users = emptyList(),
                )

            every { recordingRepository.findById(recordingId) } returns Optional.of(recording)
            every { projectRepository.findById(projectId) } returns Optional.of(project)

            val result = recordingService.getRecording(recordingId, requestingUserId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(6)
        @DisplayName("Should get recording with empty sensors")
        fun `should return recording with empty sensors`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = userId,
                    projectId = null,
                    sensors = emptyList(),
                )

            setupSuccessfulGetRecordingMocks(recording)

            val result = recordingService.getRecording(recordingId, userId)

            result.isRight() shouldBe true
            val response = result.getOrNull()
            response!!.recordingId shouldBe recordingId
            response.sensors shouldBe emptyList()

            verify(exactly = 1) { storageClient.generateGetUrl(recording.video.key) }
        }

        @Test
        @Order(7)
        @DisplayName("Should error when repository fails")
        fun `should return error when repository fails`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            every { recordingRepository.findById(recordingId) } throws
                RuntimeException("database failure")

            val result = recordingService.getRecording(recordingId, userId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()

            verify(exactly = 1) { recordingRepository.findById(recordingId) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(7)
    @DisplayName("Duplicate Recordings Tests")
    inner class DuplicateRecordingsTest {
        private fun setupSuccessfulDuplicateRecordingsMocks(
            recordings: List<RecordingEntity>,
            userId: String,
            projectId: String? = null,
        ) {
            every { recordingRepository.findAllById(recordings.map { it.recordingId }) } returns
                recordings

            projectId?.let {
                every { projectRepository.findById(it) } returns
                    Optional.of(
                        ProjectFactory.createProjectEntity(
                            projectId = it,
                            ownerId = userId,
                            recordingIds = recordings.map { recording -> recording.recordingId },
                        )
                    )
            }

            every { storageClient.copyFile(any(), any()) } returns Unit
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } answers
                {
                    firstArg()
                }
            every { projectRepository.save(any()) } answers { firstArg() }
            every { storageClient.generateGetUrl(any()) } returns "https://example.com/thumbnail"
        }

        @Test
        @Order(1)
        @DisplayName("Should successfully duplicate completed recordings")
        fun `should successfully duplicate completed recordings`() {
            val userId = IdGenerator.generateId("usr")

            val recording1 =
                RecordingFactory.createRecordingEntity(
                    recordingId = IdGenerator.generateId("rcd"),
                    userId = userId,
                    projectId = null,
                    uploadStatus = RecordingEntity.UploadStatus.COMPLETED,
                )

            val recording2 =
                RecordingFactory.createRecordingEntity(
                    recordingId = IdGenerator.generateId("rcd"),
                    userId = userId,
                    projectId = null,
                    uploadStatus = RecordingEntity.UploadStatus.COMPLETED,
                )

            val recordings = listOf(recording1, recording2)
            setupSuccessfulDuplicateRecordingsMocks(recordings, userId)

            val request =
                DuplicateRecordingRequest(
                    recordingIds = recordings.map { it.recordingId },
                    projectId = null,
                )

            val result = recordingService.duplicateRecordings(request, userId)

            result.isRight() shouldBe true
            val response = result.getOrNull()!!
            response.size shouldBe 2
            response.map { it.recordingId }.toSet().size shouldBe 2
            response.map { it.recordingId } shouldNotBe recordings.map { it.recordingId }

            verify(exactly = 1) { recordingRepository.findAllById(request.recordingIds) }
            verify(exactly = 1) { recordingRepository.saveAll(any<List<RecordingEntity>>()) }
            verify(exactly = 0) { projectRepository.findById(any()) }
            verify(exactly = 0) { projectRepository.save(any()) }
            verify(atLeast = 1) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(2)
        @DisplayName("Should successfully duplicate recordings when user has write access")
        fun `should successfully duplicate recordings when user has write access`() {
            val userId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")

            val recording1 =
                RecordingFactory.createRecordingEntity(
                    recordingId = IdGenerator.generateId("rcd"),
                    userId = userId,
                    projectId = projectId,
                    uploadStatus = RecordingEntity.UploadStatus.COMPLETED,
                )

            val recording2 =
                RecordingFactory.createRecordingEntity(
                    recordingId = IdGenerator.generateId("rcd"),
                    projectId = projectId,
                    uploadStatus = RecordingEntity.UploadStatus.COMPLETED,
                )

            val recordings = listOf(recording1, recording2)
            setupSuccessfulDuplicateRecordingsMocks(recordings, userId, projectId)

            val request =
                DuplicateRecordingRequest(
                    recordingIds = recordings.map { it.recordingId },
                    projectId = projectId,
                )

            val result = recordingService.duplicateRecordings(request, userId)

            result.isRight() shouldBe true
            val response = result.getOrNull()!!
            response.size shouldBe 2
            response.forEach { it.userId shouldBe userId }

            verify(exactly = 1) { recordingRepository.findAllById(request.recordingIds) }
            verify(exactly = 1) { projectRepository.findById(projectId) }

            val savedSlot = slot<List<RecordingEntity>>()
            verify(exactly = 1) { recordingRepository.saveAll(capture(savedSlot)) }

            val saved = savedSlot.captured
            saved shouldHaveSize 2
            saved.forEach { entity ->
                entity.userId shouldBe userId
                entity.projectId shouldBe projectId
                request.recordingIds shouldNotContain entity.recordingId
            }

            verify(exactly = 1) { projectRepository.save(any()) }
            verify(atLeast = 1) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(3)
        @DisplayName("Should error when project not found")
        fun `should return error when project not found`() {
            val userId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")

            every { recordingRepository.findAllById(listOf(recordingId)) } returns emptyList()
            every { projectRepository.findById(projectId) } returns Optional.empty()

            val request =
                DuplicateRecordingRequest(recordingIds = listOf(recordingId), projectId = projectId)

            val result = recordingService.duplicateRecordings(request, userId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()

            verify(exactly = 1) { recordingRepository.findAllById(listOf(recordingId)) }
            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 0) { recordingRepository.saveAll(any<List<RecordingEntity>>()) }
            verify(exactly = 0) { projectRepository.save(any()) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(4)
        @DisplayName("Should error when user has no write access to project")
        fun `should return error when user has no write access to project`() {
            val ownerId = IdGenerator.generateId("usr")
            val requestingUserId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")

            val recording =
                RecordingFactory.createRecordingEntity(
                    recordingId = recordingId,
                    userId = ownerId,
                    projectId = projectId,
                    uploadStatus = RecordingEntity.UploadStatus.COMPLETED,
                )

            val project =
                ProjectFactory.createProjectEntity(
                    projectId = projectId,
                    ownerId = ownerId,
                    recordingIds = listOf(recordingId),
                    users =
                        listOf(
                            ProjectFactory.createProjectUser(
                                userId = requestingUserId,
                                role = ProjectEntity.ProjectRole.VIEWER,
                            )
                        ),
                )

            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)
            every { projectRepository.findById(projectId) } returns Optional.of(project)

            val request =
                DuplicateRecordingRequest(recordingIds = listOf(recordingId), projectId = projectId)

            val result = recordingService.duplicateRecordings(request, requestingUserId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()

            verify(exactly = 1) { recordingRepository.findAllById(listOf(recordingId)) }
            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 0) { recordingRepository.saveAll(any<List<RecordingEntity>>()) }
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @Order(5)
        @DisplayName("Should duplicate completed recordings by user")
        fun `should duplicate completed recordings by user`() {
            val userId = IdGenerator.generateId("usr")
            val otherUserId = IdGenerator.generateId("usr")

            val validRecording =
                RecordingFactory.createRecordingEntity(
                    recordingId = IdGenerator.generateId("rcd"),
                    userId = userId,
                    projectId = null,
                    uploadStatus = RecordingEntity.UploadStatus.COMPLETED,
                )

            val pendingRecording =
                RecordingFactory.createRecordingEntity(
                    recordingId = IdGenerator.generateId("rcd"),
                    userId = userId,
                    projectId = null,
                    uploadStatus = RecordingEntity.UploadStatus.PENDING,
                )

            val otherUsersRecording =
                RecordingFactory.createRecordingEntity(
                    recordingId = IdGenerator.generateId("rcd"),
                    userId = otherUserId,
                    projectId = null,
                    uploadStatus = RecordingEntity.UploadStatus.COMPLETED,
                )

            val projectRecording =
                RecordingFactory.createRecordingEntity(
                    recordingId = IdGenerator.generateId("rcd"),
                    userId = userId,
                    projectId = IdGenerator.generateId("prj"),
                    uploadStatus = RecordingEntity.UploadStatus.COMPLETED,
                )

            val allRecordings =
                listOf(validRecording, pendingRecording, otherUsersRecording, projectRecording)

            setupSuccessfulDuplicateRecordingsMocks(allRecordings, userId)

            val request =
                DuplicateRecordingRequest(
                    recordingIds = allRecordings.map { it.recordingId },
                    projectId = null,
                )

            val result = recordingService.duplicateRecordings(request, userId)

            result.isRight() shouldBe true
            val response = result.getOrNull()!!
            response.size shouldBe 1

            verify(exactly = 1) { recordingRepository.findAllById(request.recordingIds) }
            verify(exactly = 1) {
                recordingRepository.saveAll(match<List<RecordingEntity>> { it.size == 1 })
            }
            verify(exactly = 0) { projectRepository.findById(any()) }
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @Order(6)
        @DisplayName("Should duplicate completed recordings from the project")
        fun `should duplicate completed recordings from the project`() {
            val userId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val otherProjectId = IdGenerator.generateId("prj")

            val validRecording =
                RecordingFactory.createRecordingEntity(
                    recordingId = IdGenerator.generateId("rcd"),
                    userId = userId,
                    projectId = projectId,
                    uploadStatus = RecordingEntity.UploadStatus.COMPLETED,
                )

            val pendingRecording =
                RecordingFactory.createRecordingEntity(
                    recordingId = IdGenerator.generateId("rcd"),
                    userId = userId,
                    projectId = projectId,
                    uploadStatus = RecordingEntity.UploadStatus.PENDING,
                )

            val otherProjectRecording =
                RecordingFactory.createRecordingEntity(
                    recordingId = IdGenerator.generateId("rcd"),
                    userId = userId,
                    projectId = otherProjectId,
                    uploadStatus = RecordingEntity.UploadStatus.COMPLETED,
                )

            val personalRecording =
                RecordingFactory.createRecordingEntity(
                    recordingId = IdGenerator.generateId("rcd"),
                    userId = userId,
                    projectId = null,
                    uploadStatus = RecordingEntity.UploadStatus.COMPLETED,
                )

            val allRecordings =
                listOf(validRecording, pendingRecording, otherProjectRecording, personalRecording)
            setupSuccessfulDuplicateRecordingsMocks(allRecordings, userId, projectId)

            val request =
                DuplicateRecordingRequest(
                    recordingIds = allRecordings.map { it.recordingId },
                    projectId = projectId,
                )

            val result = recordingService.duplicateRecordings(request, userId)

            result.isRight() shouldBe true
            val response = result.getOrNull()!!
            response.size shouldBe 1

            verify(exactly = 1) { recordingRepository.findAllById(request.recordingIds) }
            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 1) {
                recordingRepository.saveAll(match<List<RecordingEntity>> { it.size == 1 })
            }
            verify(exactly = 1) { projectRepository.save(any()) }
        }

        @Test
        @Order(7)
        @DisplayName("Should return empty list when no recordings valid")
        fun `should return empty list when no recordings valid`() {
            val userId = IdGenerator.generateId("usr")

            val pendingRecording =
                RecordingFactory.createRecordingEntity(
                    recordingId = IdGenerator.generateId("rcd"),
                    userId = userId,
                    projectId = null,
                    uploadStatus = RecordingEntity.UploadStatus.PENDING,
                )

            setupSuccessfulDuplicateRecordingsMocks(listOf(pendingRecording), userId)

            val request =
                DuplicateRecordingRequest(
                    recordingIds = listOf(pendingRecording.recordingId),
                    projectId = null,
                )

            val result = recordingService.duplicateRecordings(request, userId)

            result.isRight() shouldBe true
            result.getOrNull() shouldBe emptyList()

            verify(exactly = 1) {
                recordingRepository.findAllById(listOf(pendingRecording.recordingId))
            }
            verify(exactly = 1) {
                recordingRepository.saveAll(match<List<RecordingEntity>> { it.isEmpty() })
            }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(8)
        @DisplayName("Should return empty list when no recordings valid in project")
        fun `should return empty list when no recordings valid in project`() {
            val userId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")

            val pendingRecording =
                RecordingFactory.createRecordingEntity(
                    recordingId = IdGenerator.generateId("rcd"),
                    userId = userId,
                    projectId = projectId,
                    uploadStatus = RecordingEntity.UploadStatus.PENDING,
                )

            setupSuccessfulDuplicateRecordingsMocks(listOf(pendingRecording), userId, projectId)

            val request =
                DuplicateRecordingRequest(
                    recordingIds = listOf(pendingRecording.recordingId),
                    projectId = projectId,
                )

            val result = recordingService.duplicateRecordings(request, userId)

            result.isRight() shouldBe true
            result.getOrNull() shouldBe emptyList()

            verify(exactly = 1) {
                recordingRepository.findAllById(listOf(pendingRecording.recordingId))
            }
            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 1) {
                recordingRepository.saveAll(match<List<RecordingEntity>> { it.isEmpty() })
            }
            verify(exactly = 1) { projectRepository.save(any()) }
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @Order(9)
        @DisplayName("Should error when repository fails")
        fun `should return error when repository fails`() {
            val userId = IdGenerator.generateId("usr")
            val recordingId = IdGenerator.generateId("rcd")

            every { recordingRepository.findAllById(listOf(recordingId)) } throws
                RuntimeException("database failure")

            val request =
                DuplicateRecordingRequest(recordingIds = listOf(recordingId), projectId = null)

            val result = recordingService.duplicateRecordings(request, userId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()

            verify(exactly = 1) { recordingRepository.findAllById(listOf(recordingId)) }
            verify(exactly = 0) { recordingRepository.saveAll(any<List<RecordingEntity>>()) }
        }
    }
}

package com.openearable.api.project.application.service

import com.openearable.api.infrastructure.BaseServiceTest
import com.openearable.api.factories.TestDataFactory
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.user.interfaces.out.UserRepository
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.Instant
import java.util.Optional
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

@DisplayName("ProjectService - Duplicate Tests")
class ProjectServiceDuplicateTest : BaseServiceTest() {
    private val projectRepository = mockk<ProjectRepository>()
    private val recordingRepository = mockk<RecordingRepository>()
    private val storageClient = mockk<StorageClient>()
    private val userRepository = mockk<UserRepository>()

    private val projectService = ProjectService(
        projectRepository = projectRepository,
        recordingRepository = recordingRepository,
        storageClient = storageClient,
        userRepository = userRepository,
    )

    // ==================== Helper Methods ====================

    private fun createVideoFile(
        filename: String = "video.mp4",
        key: String = "user/rec/video/video.mp4",
    ): RecordingEntity.File = RecordingEntity.File(
        filename = filename,
        key = key,
        timestamp = Instant.now(),
        contentType = RecordingEntity.ContentType.MP4,
        sizeBytes = 1024L,
    )

    private fun createSensorFile(
        filename: String = "sensor.json",
        key: String = "user/rec/sensors/sensor.json",
    ): RecordingEntity.File = RecordingEntity.File(
        filename = filename,
        key = key,
        timestamp = Instant.now(),
        contentType = RecordingEntity.ContentType.JSON,
        sizeBytes = 512L,
    )

    private fun createSensor(
        sensorId: String = IdGenerator.generateId("sns"),
        file: RecordingEntity.File = createSensorFile(),
    ): RecordingEntity.Sensor = RecordingEntity.Sensor(
        sensorId = sensorId,
        sensorIndex = 0,
        name = "HeartRate",
        type = RecordingEntity.SensorType.HEART_RATE,
        file = file,
    )

    private fun createCompletedRecording(
        recordingId: String = IdGenerator.generateId("rcd"),
        projectId: String? = null,
        userId: String = IdGenerator.generateId("usr"),
        video: RecordingEntity.File = createVideoFile(),
        sensors: List<RecordingEntity.Sensor> = emptyList(),
        thumbnailKey: String? = null,
    ): RecordingEntity = RecordingEntity(
        recordingId = recordingId,
        name = "Test Recording",
        thumbnailKey = thumbnailKey,
        video = video,
        sensors = sensors,
        projectId = projectId,
        userId = userId,
        uploadStatus = RecordingEntity.UploadStatus.COMPLETED,
    )

    private fun createPendingRecording(
        recordingId: String = IdGenerator.generateId("rcd"),
        projectId: String? = null,
        userId: String = IdGenerator.generateId("usr"),
    ): RecordingEntity = RecordingEntity(
        recordingId = recordingId,
        name = "Pending Recording",
        thumbnailKey = null,
        video = createVideoFile(),
        sensors = emptyList(),
        projectId = projectId,
        userId = userId,
        uploadStatus = RecordingEntity.UploadStatus.PENDING,
    )

    private fun createFailedRecording(
        recordingId: String = IdGenerator.generateId("rcd"),
        projectId: String? = null,
        userId: String = IdGenerator.generateId("usr"),
    ): RecordingEntity = RecordingEntity(
        recordingId = recordingId,
        name = "Failed Recording",
        thumbnailKey = null,
        video = createVideoFile(),
        sensors = emptyList(),
        projectId = projectId,
        userId = userId,
        uploadStatus = RecordingEntity.UploadStatus.FAILED,
    )

    // ==================== Success Path ====================

    @Nested
    @DisplayName("Successful Duplication")
    inner class SuccessfulDuplication {

        @Test
        @DisplayName("Should successfully duplicate a project as owner with no recordings")
        fun testDuplicateProjectSuccessNoRecordings() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Original Project",
                recordingIds = emptyList(),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(emptyList()) } returns emptyList()
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } returns emptyList()
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            val meta = result.getOrNull()
            meta shouldNotBe null
            meta?.name shouldBe "Original Project (copy)"
            meta?.recordingAmount shouldBe 0
            meta?.userAmount shouldBe 1
        }

        @Test
        @DisplayName("Should reassign ownership to the requesting user")
        fun testDuplicateProjectReassignsOwnership() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val memberId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Shared Project",
                recordingIds = emptyList(),
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = memberId, role = ProjectEntity.ProjectRole.EDITOR),
                ),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(emptyList()) } returns emptyList()
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } returns emptyList()
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, memberId)

            // Assert
            result.isRight() shouldBe true
            verify {
                projectRepository.save(match { saved ->
                    saved.ownerId == memberId &&
                        saved.users.size == 1 &&
                        saved.users[0].userId == memberId &&
                        saved.users[0].role == ProjectEntity.ProjectRole.OWNER
                })
            }
        }

        @Test
        @DisplayName("Should append (copy) suffix to the project name")
        fun testDuplicateProjectAppendsCopySuffix() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "My Project",
                recordingIds = emptyList(),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(emptyList()) } returns emptyList()
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } returns emptyList()
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.name shouldBe "My Project (copy)"
        }

        @Test
        @DisplayName("Should generate a new projectId for the duplicate")
        fun testDuplicateProjectGeneratesNewId() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Original",
                recordingIds = emptyList(),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(emptyList()) } returns emptyList()
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } returns emptyList()
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.projectId shouldNotBe projectId
        }

        @Test
        @DisplayName("Should allow VIEWER to duplicate a project")
        fun testDuplicateProjectAsViewer() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val viewerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Viewable Project",
                recordingIds = emptyList(),
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = viewerId, role = ProjectEntity.ProjectRole.VIEWER),
                ),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(emptyList()) } returns emptyList()
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } returns emptyList()
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, viewerId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.name shouldBe "Viewable Project (copy)"
        }

        @Test
        @DisplayName("Should allow EDITOR to duplicate a project")
        fun testDuplicateProjectAsEditor() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val editorId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Editable Project",
                recordingIds = emptyList(),
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = editorId, role = ProjectEntity.ProjectRole.EDITOR),
                ),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(emptyList()) } returns emptyList()
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } returns emptyList()
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, editorId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.name shouldBe "Editable Project (copy)"
        }
    }

    // ==================== Permission Checks ====================

    @Nested
    @DisplayName("Permission Checks")
    inner class PermissionChecks {

        @Test
        @DisplayName("Should return NotAllowedError when user is not a member of the project")
        fun testDuplicateProjectNotAMember() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val nonMemberId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Private Project",
                recordingIds = emptyList(),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)

            // Act
            val result = projectService.duplicateProject(projectId, nonMemberId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()
            result.leftOrNull()?.message shouldContain "not a member"
        }

        @Test
        @DisplayName("Should return NotAllowedError when user list is empty (edge case)")
        fun testDuplicateProjectEmptyUserList() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = ProjectEntity(
                projectId = projectId,
                projectName = "Empty Users Project",
                ownerId = userId,
                recordingIds = emptyList(),
                users = emptyList(),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)

            // Act
            val result = projectService.duplicateProject(projectId, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()
        }
    }

    // ==================== Not Found ====================

    @Nested
    @DisplayName("Not Found Errors")
    inner class NotFoundErrors {

        @Test
        @DisplayName("Should return NotFoundError when project does not exist")
        fun testDuplicateProjectNotFound() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val nonExistentProjectId = IdGenerator.generateId("prj")

            every { projectRepository.findById(nonExistentProjectId) } returns Optional.empty()

            // Act
            val result = projectService.duplicateProject(nonExistentProjectId, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()
            result.leftOrNull()?.message shouldContain nonExistentProjectId
            verify { projectRepository.findById(nonExistentProjectId) }
        }
    }

    // ==================== Exception Handling ====================

    @Nested
    @DisplayName("Exception Handling")
    inner class ExceptionHandling {

        @Test
        @DisplayName("Should return InternalError when repository throws an exception")
        fun testDuplicateProjectRepositoryException() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")

            every { projectRepository.findById(projectId) } throws RuntimeException("Database unavailable")

            // Act
            val result = projectService.duplicateProject(projectId, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should return InternalError when recordingRepository throws during duplication")
        fun testDuplicateProjectRecordingRepoException() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Project With Recordings",
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } throws RuntimeException("Recording fetch failed")

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should return InternalError when storageClient.copyFile throws during duplication")
        fun testDuplicateProjectStorageCopyException() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val recording = createCompletedRecording(
                recordingId = recordingId,
                projectId = projectId,
                userId = ownerId,
            )
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Project",
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)
            every { storageClient.copyFile(any(), any()) } throws RuntimeException("S3 copy failed")

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should return InternalError when projectRepository.save throws during duplication")
        fun testDuplicateProjectSaveException() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Project",
                recordingIds = emptyList(),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(emptyList()) } returns emptyList()
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } returns emptyList()
            every { projectRepository.save(any()) } throws RuntimeException("Save failed")

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }
    }

    // ==================== Recording Duplication Logic ====================

    @Nested
    @DisplayName("Recording Duplication")
    inner class RecordingDuplication {

        @Test
        @DisplayName("Should duplicate COMPLETED recordings and skip PENDING ones")
        fun testDuplicateProjectFiltersOutPendingRecordings() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val completedRecId = IdGenerator.generateId("rcd")
            val pendingRecId = IdGenerator.generateId("rcd")

            val completedRecording = createCompletedRecording(
                recordingId = completedRecId,
                projectId = projectId,
                userId = ownerId,
            )
            val pendingRecording = createPendingRecording(
                recordingId = pendingRecId,
                projectId = projectId,
                userId = ownerId,
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Mixed Status Project",
                recordingIds = listOf(completedRecId, pendingRecId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(completedRecId, pendingRecId)) } returns
                listOf(completedRecording, pendingRecording)
            every { storageClient.copyFile(any(), any()) } returns Unit
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } answers { firstArg() }
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            val meta = result.getOrNull()
            meta shouldNotBe null
            // Only the completed recording should be duplicated
            meta?.recordingAmount shouldBe 1
        }

        @Test
        @DisplayName("Should duplicate COMPLETED recordings and skip FAILED ones")
        fun testDuplicateProjectFiltersOutFailedRecordings() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val completedRecId = IdGenerator.generateId("rcd")
            val failedRecId = IdGenerator.generateId("rcd")

            val completedRecording = createCompletedRecording(
                recordingId = completedRecId,
                projectId = projectId,
                userId = ownerId,
            )
            val failedRecording = createFailedRecording(
                recordingId = failedRecId,
                projectId = projectId,
                userId = ownerId,
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Project With Failed",
                recordingIds = listOf(completedRecId, failedRecId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(completedRecId, failedRecId)) } returns
                listOf(completedRecording, failedRecording)
            every { storageClient.copyFile(any(), any()) } returns Unit
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } answers { firstArg() }
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.recordingAmount shouldBe 1
        }

        @Test
        @DisplayName("Should skip all recordings when none are COMPLETED")
        fun testDuplicateProjectNoCompletedRecordings() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val pendingRecId = IdGenerator.generateId("rcd")
            val failedRecId = IdGenerator.generateId("rcd")

            val pendingRecording = createPendingRecording(
                recordingId = pendingRecId,
                projectId = projectId,
                userId = ownerId,
            )
            val failedRecording = createFailedRecording(
                recordingId = failedRecId,
                projectId = projectId,
                userId = ownerId,
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "No Completed",
                recordingIds = listOf(pendingRecId, failedRecId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(pendingRecId, failedRecId)) } returns
                listOf(pendingRecording, failedRecording)
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } answers { firstArg() }
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.recordingAmount shouldBe 0
        }

        @Test
        @DisplayName("Should copy video file in S3 for each duplicated recording")
        fun testDuplicateProjectCopiesVideoInStorage() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val videoKey = "original/user/video/video.mp4"
            val recording = createCompletedRecording(
                recordingId = recordingId,
                projectId = projectId,
                userId = ownerId,
                video = createVideoFile(key = videoKey),
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Video Project",
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)
            every { storageClient.copyFile(any(), any()) } returns Unit
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } answers { firstArg() }
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify { storageClient.copyFile(videoKey, any()) }
        }

        @Test
        @DisplayName("Should copy sensor files in S3 for each duplicated recording")
        fun testDuplicateProjectCopiesSensorFilesInStorage() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val sensorKey = "original/user/sensors/sensor.json"
            val sensor = createSensor(file = createSensorFile(key = sensorKey))
            val recording = createCompletedRecording(
                recordingId = recordingId,
                projectId = projectId,
                userId = ownerId,
                sensors = listOf(sensor),
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Sensor Project",
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)
            every { storageClient.copyFile(any(), any()) } returns Unit
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } answers { firstArg() }
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            // One copyFile for video + one copyFile for sensor
            verify(exactly = 2) { storageClient.copyFile(any(), any()) }
            verify { storageClient.copyFile(sensorKey, any()) }
        }

        @Test
        @DisplayName("Should copy thumbnail in S3 when recording has a thumbnail")
        fun testDuplicateProjectCopiesThumbnailInStorage() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val thumbnailKey = "original/user/video/thumbnail"
            val recording = createCompletedRecording(
                recordingId = recordingId,
                projectId = projectId,
                userId = ownerId,
                thumbnailKey = thumbnailKey,
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Thumbnail Project",
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)
            every { storageClient.copyFile(any(), any()) } returns Unit
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } answers { firstArg() }
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            // One copyFile for video + one copyFile for thumbnail
            verify(exactly = 2) { storageClient.copyFile(any(), any()) }
            verify { storageClient.copyFile(thumbnailKey, any()) }
        }

        @Test
        @DisplayName("Should not copy thumbnail when recording has no thumbnail")
        fun testDuplicateProjectSkipsThumbnailWhenNull() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val recording = createCompletedRecording(
                recordingId = recordingId,
                projectId = projectId,
                userId = ownerId,
                thumbnailKey = null,
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "No Thumbnail Project",
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)
            every { storageClient.copyFile(any(), any()) } returns Unit
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } answers { firstArg() }
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            // Only one copyFile for video, no thumbnail copy
            verify(exactly = 1) { storageClient.copyFile(any(), any()) }
        }

        @Test
        @DisplayName("Should generate new recording IDs for duplicated recordings")
        fun testDuplicateProjectGeneratesNewRecordingIds() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val originalRecordingId = IdGenerator.generateId("rcd")
            val recording = createCompletedRecording(
                recordingId = originalRecordingId,
                projectId = projectId,
                userId = ownerId,
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "ID Test Project",
                recordingIds = listOf(originalRecordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(originalRecordingId)) } returns listOf(recording)
            every { storageClient.copyFile(any(), any()) } returns Unit
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } answers { firstArg() }
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify {
                recordingRepository.saveAll(match<List<RecordingEntity>> { recordings ->
                    recordings.all { it.recordingId != originalRecordingId }
                })
            }
        }

        @Test
        @DisplayName("Should generate new sensor IDs for duplicated sensors")
        fun testDuplicateProjectGeneratesNewSensorIds() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val originalSensorId = IdGenerator.generateId("sns")
            val sensor = createSensor(sensorId = originalSensorId)
            val recording = createCompletedRecording(
                recordingId = recordingId,
                projectId = projectId,
                userId = ownerId,
                sensors = listOf(sensor),
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Sensor ID Project",
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)
            every { storageClient.copyFile(any(), any()) } returns Unit
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } answers { firstArg() }
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify {
                recordingRepository.saveAll(match<List<RecordingEntity>> { recordings ->
                    recordings.all { rec ->
                        rec.sensors.all { it.sensorId != originalSensorId }
                    }
                })
            }
        }

        @Test
        @DisplayName("Should set the duplicated recording projectId to the new project ID")
        fun testDuplicateProjectSetsNewProjectIdOnRecordings() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val recording = createCompletedRecording(
                recordingId = recordingId,
                projectId = projectId,
                userId = ownerId,
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "ProjectId Test",
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)
            every { storageClient.copyFile(any(), any()) } returns Unit
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } answers { firstArg() }
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify {
                recordingRepository.saveAll(match<List<RecordingEntity>> { recordings ->
                    recordings.all { it.projectId != projectId && it.projectId != null }
                })
            }
        }

        @Test
        @DisplayName("Should duplicate multiple completed recordings with sensors and thumbnails")
        fun testDuplicateProjectMultipleRecordingsWithSensorsAndThumbnails() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recId1 = IdGenerator.generateId("rcd")
            val recId2 = IdGenerator.generateId("rcd")

            val sensor1 = createSensor()
            val sensor2 = createSensor()

            val recording1 = createCompletedRecording(
                recordingId = recId1,
                projectId = projectId,
                userId = ownerId,
                sensors = listOf(sensor1),
                thumbnailKey = "thumb1",
            )
            val recording2 = createCompletedRecording(
                recordingId = recId2,
                projectId = projectId,
                userId = ownerId,
                sensors = listOf(sensor2),
                thumbnailKey = "thumb2",
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Multi Recording Project",
                recordingIds = listOf(recId1, recId2),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recId1, recId2)) } returns
                listOf(recording1, recording2)
            every { storageClient.copyFile(any(), any()) } returns Unit
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } answers { firstArg() }
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.recordingAmount shouldBe 2
            // 2 videos + 2 sensors + 2 thumbnails = 6 copy calls
            verify(exactly = 6) { storageClient.copyFile(any(), any()) }
        }

        @Test
        @DisplayName("Should save duplicated recordings via recordingRepository.saveAll")
        fun testDuplicateProjectSavesRecordings() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val recording = createCompletedRecording(
                recordingId = recordingId,
                projectId = projectId,
                userId = ownerId,
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Save Test Project",
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)
            every { storageClient.copyFile(any(), any()) } returns Unit
            every { recordingRepository.saveAll(any<List<RecordingEntity>>()) } answers { firstArg() }
            every { projectRepository.save(any()) } answers { firstArg() }

            // Act
            val result = projectService.duplicateProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 1) { recordingRepository.saveAll(any<List<RecordingEntity>>()) }
        }
    }
}


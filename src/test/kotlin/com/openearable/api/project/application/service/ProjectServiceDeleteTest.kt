package com.openearable.api.project.application.service

import com.openearable.api.common.BaseServiceTest
import com.openearable.api.common.TestDataFactory
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.infrastructure.BaseServiceTest
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.user.interfaces.out.UserRepository
import io.kotest.matchers.shouldBe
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

@DisplayName("ProjectService - Delete Tests")
class ProjectServiceDeleteTest : BaseServiceTest() {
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

    // ==================== Successful Deletion ====================

    @Nested
    @DisplayName("Successful Deletion")
    inner class SuccessfulDeletion {

        @Test
        @DisplayName("Should successfully delete a project with no recordings")
        fun testDeleteProjectSuccessNoRecordings() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Empty Project",
                recordingIds = emptyList(),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(emptyList()) } returns emptyList()
            every { recordingRepository.deleteAll(emptyList()) } returns Unit
            every { projectRepository.delete(project) } returns Unit

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 1) { recordingRepository.findAllById(emptyList()) }
            verify(exactly = 1) { recordingRepository.deleteAll(emptyList()) }
            verify(exactly = 1) { projectRepository.delete(project) }
        }

        @Test
        @DisplayName("Should delete video files from S3 for each recording")
        fun testDeleteProjectDeletesVideoFiles() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val videoKey = "users/owner/video/video.mp4"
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
            every { storageClient.deleteFile(any()) } returns Unit
            every { recordingRepository.deleteAll(listOf(recording)) } returns Unit
            every { projectRepository.delete(project) } returns Unit

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify { storageClient.deleteFile(videoKey) }
        }

        @Test
        @DisplayName("Should delete thumbnail from S3 when recording has a thumbnail")
        fun testDeleteProjectDeletesThumbnail() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val thumbnailKey = "users/owner/video/thumbnail.jpg"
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
            every { storageClient.deleteFile(any()) } returns Unit
            every { recordingRepository.deleteAll(listOf(recording)) } returns Unit
            every { projectRepository.delete(project) } returns Unit

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            // One for video + one for thumbnail
            verify(exactly = 2) { storageClient.deleteFile(any()) }
            verify { storageClient.deleteFile(thumbnailKey) }
        }

        @Test
        @DisplayName("Should not delete thumbnail from S3 when recording has no thumbnail")
        fun testDeleteProjectSkipsThumbnailWhenNull() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val videoKey = "users/owner/video/video.mp4"
            val recording = createCompletedRecording(
                recordingId = recordingId,
                projectId = projectId,
                userId = ownerId,
                video = createVideoFile(key = videoKey),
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
            every { storageClient.deleteFile(any()) } returns Unit
            every { recordingRepository.deleteAll(listOf(recording)) } returns Unit
            every { projectRepository.delete(project) } returns Unit

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            // Only one call for the video file, no thumbnail
            verify(exactly = 1) { storageClient.deleteFile(any()) }
            verify { storageClient.deleteFile(videoKey) }
        }

        @Test
        @DisplayName("Should delete sensor files from S3 for each recording")
        fun testDeleteProjectDeletesSensorFiles() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val sensorKey = "users/owner/sensors/sensor.json"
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
            every { storageClient.deleteFile(any()) } returns Unit
            every { recordingRepository.deleteAll(listOf(recording)) } returns Unit
            every { projectRepository.delete(project) } returns Unit

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            // One for video + one for sensor
            verify(exactly = 2) { storageClient.deleteFile(any()) }
            verify { storageClient.deleteFile(sensorKey) }
        }

        @Test
        @DisplayName("Should delete all S3 files for multiple recordings with sensors and thumbnails")
        fun testDeleteProjectMultipleRecordingsWithSensorsAndThumbnails() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recId1 = IdGenerator.generateId("rcd")
            val recId2 = IdGenerator.generateId("rcd")

            val videoKey1 = "users/owner/rec1/video.mp4"
            val thumbnailKey1 = "users/owner/rec1/thumb.jpg"
            val sensorKey1 = "users/owner/rec1/sensor.json"
            val videoKey2 = "users/owner/rec2/video.mp4"
            val thumbnailKey2 = "users/owner/rec2/thumb.jpg"
            val sensorKey2a = "users/owner/rec2/sensor_a.json"
            val sensorKey2b = "users/owner/rec2/sensor_b.json"

            val recording1 = createCompletedRecording(
                recordingId = recId1,
                projectId = projectId,
                userId = ownerId,
                video = createVideoFile(key = videoKey1),
                thumbnailKey = thumbnailKey1,
                sensors = listOf(createSensor(file = createSensorFile(key = sensorKey1))),
            )
            val recording2 = createCompletedRecording(
                recordingId = recId2,
                projectId = projectId,
                userId = ownerId,
                video = createVideoFile(key = videoKey2),
                thumbnailKey = thumbnailKey2,
                sensors = listOf(
                    createSensor(file = createSensorFile(key = sensorKey2a)),
                    createSensor(file = createSensorFile(key = sensorKey2b)),
                ),
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Multi Recording Project",
                recordingIds = listOf(recId1, recId2),
            )

            val recordings = listOf(recording1, recording2)

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recId1, recId2)) } returns recordings
            every { storageClient.deleteFile(any()) } returns Unit
            every { recordingRepository.deleteAll(recordings) } returns Unit
            every { projectRepository.delete(project) } returns Unit

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            // rec1: video + thumbnail + 1 sensor = 3
            // rec2: video + thumbnail + 2 sensors = 4
            // total = 7
            verify(exactly = 7) { storageClient.deleteFile(any()) }
            verify { storageClient.deleteFile(videoKey1) }
            verify { storageClient.deleteFile(thumbnailKey1) }
            verify { storageClient.deleteFile(sensorKey1) }
            verify { storageClient.deleteFile(videoKey2) }
            verify { storageClient.deleteFile(thumbnailKey2) }
            verify { storageClient.deleteFile(sensorKey2a) }
            verify { storageClient.deleteFile(sensorKey2b) }
        }

        @Test
        @DisplayName("Should delete all recordings from database")
        fun testDeleteProjectDeletesRecordingsFromDatabase() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recId1 = IdGenerator.generateId("rcd")
            val recId2 = IdGenerator.generateId("rcd")

            val recording1 = createCompletedRecording(
                recordingId = recId1,
                projectId = projectId,
                userId = ownerId,
            )
            val recording2 = createCompletedRecording(
                recordingId = recId2,
                projectId = projectId,
                userId = ownerId,
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "DB Delete Project",
                recordingIds = listOf(recId1, recId2),
            )

            val recordings = listOf(recording1, recording2)

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recId1, recId2)) } returns recordings
            every { storageClient.deleteFile(any()) } returns Unit
            every { recordingRepository.deleteAll(recordings) } returns Unit
            every { projectRepository.delete(project) } returns Unit

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 1) { recordingRepository.deleteAll(recordings) }
            verify(exactly = 1) { projectRepository.delete(project) }
        }

        @Test
        @DisplayName("Should delete project from database after deleting recordings and S3 files")
        fun testDeleteProjectDeletesProjectFromDatabase() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "DB Project Delete",
                recordingIds = emptyList(),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(emptyList()) } returns emptyList()
            every { recordingRepository.deleteAll(emptyList()) } returns Unit
            every { projectRepository.delete(project) } returns Unit

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 1) { projectRepository.delete(project) }
        }

        @Test
        @DisplayName("Should not call storageClient when project has no recordings")
        fun testDeleteProjectNoStorageCallsWhenNoRecordings() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "No Recordings",
                recordingIds = emptyList(),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(emptyList()) } returns emptyList()
            every { recordingRepository.deleteAll(emptyList()) } returns Unit
            every { projectRepository.delete(project) } returns Unit

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 0) { storageClient.deleteFile(any()) }
        }
    }

    // ==================== Permission Checks ====================

    @Nested
    @DisplayName("Permission Checks")
    inner class PermissionChecks {

        @Test
        @DisplayName("Should return NotAllowedError when non-owner tries to delete project")
        fun testDeleteProjectNonOwner() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val nonOwnerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Protected Project",
                recordingIds = emptyList(),
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = nonOwnerId, role = ProjectEntity.ProjectRole.EDITOR),
                ),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)

            // Act
            val result = projectService.deleteProject(projectId, nonOwnerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()
            result.leftOrNull()?.message shouldContain "Only owners can delete projects"
        }

        @Test
        @DisplayName("Should return NotAllowedError when VIEWER tries to delete project")
        fun testDeleteProjectAsViewer() {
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

            // Act
            val result = projectService.deleteProject(projectId, viewerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()
        }

        @Test
        @DisplayName("Should return NotAllowedError when EDITOR tries to delete project")
        fun testDeleteProjectAsEditor() {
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

            // Act
            val result = projectService.deleteProject(projectId, editorId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()
        }

        @Test
        @DisplayName("Should return NotAllowedError when a completely unrelated user tries to delete project")
        fun testDeleteProjectAsUnrelatedUser() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val strangerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Private Project",
                recordingIds = emptyList(),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)

            // Act
            val result = projectService.deleteProject(projectId, strangerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()
        }

        @Test
        @DisplayName("Should not delete recordings or S3 files when permission check fails")
        fun testDeleteProjectNoSideEffectsOnPermissionFailure() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val nonOwnerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Protected Project",
                recordingIds = listOf(IdGenerator.generateId("rcd")),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)

            // Act
            val result = projectService.deleteProject(projectId, nonOwnerId)

            // Assert
            result.isLeft() shouldBe true
            verify(exactly = 0) { recordingRepository.findAllById(any()) }
            verify(exactly = 0) { storageClient.deleteFile(any()) }
            verify(exactly = 0) { recordingRepository.deleteAll(any<List<RecordingEntity>>()) }
            verify(exactly = 0) { projectRepository.delete(any()) }
        }
    }

    // ==================== Not Found Errors ====================

    @Nested
    @DisplayName("Not Found Errors")
    inner class NotFoundErrors {

        @Test
        @DisplayName("Should return NotFoundError when project does not exist")
        fun testDeleteProjectNotFound() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val nonExistentProjectId = IdGenerator.generateId("prj")

            every { projectRepository.findById(nonExistentProjectId) } returns Optional.empty()

            // Act
            val result = projectService.deleteProject(nonExistentProjectId, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()
            result.leftOrNull()?.message shouldContain nonExistentProjectId
            verify { projectRepository.findById(nonExistentProjectId) }
        }

        @Test
        @DisplayName("Should not call any delete operations when project is not found")
        fun testDeleteProjectNotFoundNoSideEffects() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val nonExistentProjectId = IdGenerator.generateId("prj")

            every { projectRepository.findById(nonExistentProjectId) } returns Optional.empty()

            // Act
            val result = projectService.deleteProject(nonExistentProjectId, userId)

            // Assert
            result.isLeft() shouldBe true
            verify(exactly = 0) { recordingRepository.findAllById(any()) }
            verify(exactly = 0) { storageClient.deleteFile(any()) }
            verify(exactly = 0) { recordingRepository.deleteAll(any<List<RecordingEntity>>()) }
            verify(exactly = 0) { projectRepository.delete(any()) }
        }
    }

    // ==================== Exception Handling ====================

    @Nested
    @DisplayName("Exception Handling")
    inner class ExceptionHandling {

        @Test
        @DisplayName("Should return InternalError when projectRepository.findById throws an exception")
        fun testDeleteProjectFindByIdException() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")

            every { projectRepository.findById(projectId) } throws RuntimeException("Database unavailable")

            // Act
            val result = projectService.deleteProject(projectId, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should return InternalError when recordingRepository.findAllById throws an exception")
        fun testDeleteProjectFindRecordingsException() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Exception Project",
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } throws RuntimeException("Recording fetch failed")

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should return InternalError when storageClient.deleteFile throws an exception")
        fun testDeleteProjectStorageDeleteException() {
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
                projectName = "Storage Exception Project",
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)
            every { storageClient.deleteFile(any()) } throws RuntimeException("S3 delete failed")

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should return InternalError when recordingRepository.deleteAll throws an exception")
        fun testDeleteProjectDeleteAllRecordingsException() {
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
                projectName = "Delete All Exception",
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)
            every { storageClient.deleteFile(any()) } returns Unit
            every { recordingRepository.deleteAll(listOf(recording)) } throws RuntimeException("Delete recordings failed")

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should return InternalError when projectRepository.delete throws an exception")
        fun testDeleteProjectDeleteProjectException() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Project Delete Exception",
                recordingIds = emptyList(),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(emptyList()) } returns emptyList()
            every { recordingRepository.deleteAll(emptyList()) } returns Unit
            every { projectRepository.delete(project) } throws RuntimeException("Delete project failed")

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }
    }

    // ==================== Cascading Delete Behavior ====================

    @Nested
    @DisplayName("Cascading Delete Behavior")
    inner class CascadingDeleteBehavior {

        @Test
        @DisplayName("Should delete S3 files then recordings then project in order")
        fun testDeleteProjectOrderOfOperations() {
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
                projectName = "Order Project",
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)
            every { storageClient.deleteFile(any()) } returns Unit
            every { recordingRepository.deleteAll(listOf(recording)) } returns Unit
            every { projectRepository.delete(project) } returns Unit

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify { storageClient.deleteFile(any()) }
            verify { recordingRepository.deleteAll(listOf(recording)) }
            verify { projectRepository.delete(project) }
        }

        @Test
        @DisplayName("Should handle recordings with multiple sensors correctly")
        fun testDeleteProjectRecordingWithMultipleSensors() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val sensorKey1 = "users/owner/sensors/heart_rate.json"
            val sensorKey2 = "users/owner/sensors/thermometer.json"
            val sensorKey3 = "users/owner/sensors/accelerometer.json"

            val sensors = listOf(
                createSensor(file = createSensorFile(key = sensorKey1)),
                createSensor(file = createSensorFile(key = sensorKey2)),
                createSensor(file = createSensorFile(key = sensorKey3)),
            )
            val recording = createCompletedRecording(
                recordingId = recordingId,
                projectId = projectId,
                userId = ownerId,
                sensors = sensors,
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Multi Sensor Project",
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)
            every { storageClient.deleteFile(any()) } returns Unit
            every { recordingRepository.deleteAll(listOf(recording)) } returns Unit
            every { projectRepository.delete(project) } returns Unit

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            // 1 video + 3 sensors = 4
            verify(exactly = 4) { storageClient.deleteFile(any()) }
            verify { storageClient.deleteFile(sensorKey1) }
            verify { storageClient.deleteFile(sensorKey2) }
            verify { storageClient.deleteFile(sensorKey3) }
        }

        @Test
        @DisplayName("Should delete all S3 files for recording with video, thumbnail, and sensors")
        fun testDeleteProjectRecordingWithAllFileTypes() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val videoKey = "users/owner/rec/video.mp4"
            val thumbnailKey = "users/owner/rec/thumb.jpg"
            val sensorKey = "users/owner/rec/sensor.json"

            val recording = createCompletedRecording(
                recordingId = recordingId,
                projectId = projectId,
                userId = ownerId,
                video = createVideoFile(key = videoKey),
                thumbnailKey = thumbnailKey,
                sensors = listOf(createSensor(file = createSensorFile(key = sensorKey))),
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = ownerId,
                projectName = "Full Recording Project",
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)
            every { storageClient.deleteFile(any()) } returns Unit
            every { recordingRepository.deleteAll(listOf(recording)) } returns Unit
            every { projectRepository.delete(project) } returns Unit

            // Act
            val result = projectService.deleteProject(projectId, ownerId)

            // Assert
            result.isRight() shouldBe true
            // 1 video + 1 thumbnail + 1 sensor = 3
            verify(exactly = 3) { storageClient.deleteFile(any()) }
            verify { storageClient.deleteFile(videoKey) }
            verify { storageClient.deleteFile(thumbnailKey) }
            verify { storageClient.deleteFile(sensorKey) }
        }
    }
}

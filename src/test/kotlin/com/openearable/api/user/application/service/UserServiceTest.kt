package com.openearable.api.user.application.service

import arrow.core.Either
import com.openearable.api.infrastructure.BaseServiceTest
import com.openearable.api.factories.TestDataFactory
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.project.application.service.ProjectService
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.recording.application.service.RecordingService
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.storage.model.dto.FileMetadata
import com.openearable.api.storage.model.dto.PresignedPut
import com.openearable.api.user.interfaces.out.UserRepository
import com.openearable.api.user.model.http.CompletePhotoUploadRequest
import com.openearable.api.user.model.http.UploadPhotoRequest
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.util.Optional

@DisplayName("UserService Tests")
class UserServiceTest : BaseServiceTest() {

    private val userRepository = mockk<UserRepository>()
    private val storageClient = mockk<StorageClient>()
    private val projectRepository = mockk<ProjectRepository>()
    private val recordingRepository = mockk<RecordingRepository>()
    private val projectService = mockk<ProjectService>()
    private val recordingService = mockk<RecordingService>()

    private val userService = UserService(
        userRepository = userRepository,
        storageClient = storageClient,
        projectRepository = projectRepository,
        recordingRepository = recordingRepository,
        projectService = projectService,
        recordingService = recordingService,
    )

    // ==================== uploadNewPhoto Tests ====================

    @Nested
    @DisplayName("uploadNewPhoto")
    inner class UploadNewPhotoTests {

        @Test
        @DisplayName("Should generate presigned PUT URL for PNG content type")
        fun testUploadNewPhotoPng() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = UploadPhotoRequest(contentType = RecordingEntity.ContentType.PNG)
            val expectedKey = "users/$userId/profile_picture"
            val presignedPut = PresignedPut(
                url = "https://s3.example.com/presigned-put-url",
                requiredHeaders = mapOf("Content-Type" to "image/png"),
                key = expectedKey,
            )

            every { storageClient.generatePutUrl(any(), RecordingEntity.ContentType.PNG) } returns presignedPut

            // Act
            val result = userService.uploadNewPhoto(request, userId)

            // Assert
            result.isRight() shouldBe true
            val response = result.getOrNull()
            response shouldNotBe null
            response?.uploadUrl shouldBe "https://s3.example.com/presigned-put-url"
            response?.key shouldBe expectedKey
            response?.requiredHeaders?.get("Content-Type") shouldBe "image/png"

            verify { storageClient.generatePutUrl(any(), RecordingEntity.ContentType.PNG) }
        }

        @Test
        @DisplayName("Should generate presigned PUT URL for JPEG content type")
        fun testUploadNewPhotoJpeg() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = UploadPhotoRequest(contentType = RecordingEntity.ContentType.JPEG)
            val presignedPut = PresignedPut(
                url = "https://s3.example.com/presigned-put-url-jpeg",
                requiredHeaders = mapOf("Content-Type" to "image/jpeg"),
                key = "users/$userId/profile_picture",
            )

            every { storageClient.generatePutUrl(any(), RecordingEntity.ContentType.JPEG) } returns presignedPut

            // Act
            val result = userService.uploadNewPhoto(request, userId)

            // Assert
            result.isRight() shouldBe true
            val response = result.getOrNull()
            response?.requiredHeaders?.get("Content-Type") shouldBe "image/jpeg"

            verify { storageClient.generatePutUrl(any(), RecordingEntity.ContentType.JPEG) }
        }

        @Test
        @DisplayName("Should return InternalError when storageClient throws exception")
        fun testUploadNewPhotoStorageException() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = UploadPhotoRequest(contentType = RecordingEntity.ContentType.PNG)

            every { storageClient.generatePutUrl(any(), any()) } throws RuntimeException("S3 unavailable")

            // Act
            val result = userService.uploadNewPhoto(request, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should use correct key format with userId and profile_picture")
        fun testUploadNewPhotoKeyFormat() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = UploadPhotoRequest(contentType = RecordingEntity.ContentType.PNG)
            val capturedKey = mutableListOf<String>()

            every { storageClient.generatePutUrl(capture(capturedKey), any()) } returns PresignedPut(
                url = "https://s3.example.com/url",
                requiredHeaders = mapOf(),
                key = "captured-key",
            )

            // Act
            userService.uploadNewPhoto(request, userId)

            // Assert
            capturedKey.first() shouldContain userId
            capturedKey.first() shouldContain "profile_picture"
        }
    }

    // ==================== completePhotoUpload Tests ====================

    @Nested
    @DisplayName("completePhotoUpload")
    inner class CompletePhotoUploadTests {

        @Test
        @DisplayName("Should complete photo upload successfully with no previous photo")
        fun testCompletePhotoUploadSuccessNoPreviousPhoto() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val photoKey = "users/$userId/profile_picture"
            val request = CompletePhotoUploadRequest(key = photoKey)
            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)
            val photoUrl = "https://s3.example.com/$photoKey?presigned"

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { storageClient.getFileMetadata(photoKey) } returns FileMetadata(
                contentType = "image/png",
                sizeBytes = 1024L,
            )
            every { userRepository.save(any()) } answers { firstArg() }
            every { storageClient.generateGetUrl(photoKey) } returns photoUrl

            // Act
            val result = userService.completePhotoUpload(request, userId)

            // Assert
            result.isRight() shouldBe true
            val dto = result.getOrNull()
            dto shouldNotBe null
            dto?.photoUrl shouldBe photoUrl
            dto?.userId shouldBe userId

            verify { userRepository.findById(userId) }
            verify { storageClient.getFileMetadata(photoKey) }
            verify { userRepository.save(any()) }
            verify { storageClient.generateGetUrl(photoKey) }
            verify(exactly = 0) { storageClient.deleteFile(any()) }
        }

        @Test
        @DisplayName("Should delete old photo when user has existing photo")
        fun testCompletePhotoUploadDeletesOldPhoto() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val oldPhotoKey = "users/$userId/old_profile_picture"
            val newPhotoKey = "users/$userId/profile_picture"
            val request = CompletePhotoUploadRequest(key = newPhotoKey)
            val user = TestDataFactory.createUser(userId = userId, pictureKey = oldPhotoKey)
            val photoUrl = "https://s3.example.com/$newPhotoKey?presigned"

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { storageClient.getFileMetadata(newPhotoKey) } returns FileMetadata(
                contentType = "image/jpeg",
                sizeBytes = 2048L,
            )
            every { storageClient.deleteFile(oldPhotoKey) } returns Unit
            every { userRepository.save(any()) } answers { firstArg() }
            every { storageClient.generateGetUrl(newPhotoKey) } returns photoUrl

            // Act
            val result = userService.completePhotoUpload(request, userId)

            // Assert
            result.isRight() shouldBe true
            verify { storageClient.deleteFile(oldPhotoKey) }
            verify { storageClient.generateGetUrl(newPhotoKey) }
        }

        @Test
        @DisplayName("Should return BadRequestError when file upload is not finalized (null metadata)")
        fun testCompletePhotoUploadNotFinalizedNull() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val photoKey = "users/$userId/profile_picture"
            val request = CompletePhotoUploadRequest(key = photoKey)
            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { storageClient.getFileMetadata(photoKey) } returns null

            // Act
            val result = userService.completePhotoUpload(request, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.BadRequestError>()
            result.leftOrNull()?.message shouldContain "isn't finalized"

            verify(exactly = 0) { userRepository.save(any()) }
        }

        @Test
        @DisplayName("Should return BadRequestError when file upload has zero size")
        fun testCompletePhotoUploadZeroSize() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val photoKey = "users/$userId/profile_picture"
            val request = CompletePhotoUploadRequest(key = photoKey)
            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { storageClient.getFileMetadata(photoKey) } returns FileMetadata(
                contentType = "image/png",
                sizeBytes = 0L,
            )

            // Act
            val result = userService.completePhotoUpload(request, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.BadRequestError>()
            result.leftOrNull()?.message shouldContain "isn't finalized"

            verify(exactly = 0) { userRepository.save(any()) }
        }

        @Test
        @DisplayName("Should return InternalError when user is not found")
        fun testCompletePhotoUploadUserNotFound() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val photoKey = "users/$userId/profile_picture"
            val request = CompletePhotoUploadRequest(key = photoKey)

            every { userRepository.findById(userId) } returns Optional.empty()

            // Act
            val result = userService.completePhotoUpload(request, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()

            verify(exactly = 0) { storageClient.getFileMetadata(any()) }
        }

        @Test
        @DisplayName("Should return InternalError when storageClient throws exception")
        fun testCompletePhotoUploadStorageException() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val photoKey = "users/$userId/profile_picture"
            val request = CompletePhotoUploadRequest(key = photoKey)
            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { storageClient.getFileMetadata(photoKey) } throws RuntimeException("S3 error")

            // Act
            val result = userService.completePhotoUpload(request, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should update user's pictureKey to new key")
        fun testCompletePhotoUploadUpdatesPictureKey() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val newPhotoKey = "users/$userId/profile_picture"
            val request = CompletePhotoUploadRequest(key = newPhotoKey)
            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { storageClient.getFileMetadata(newPhotoKey) } returns FileMetadata(
                contentType = "image/png",
                sizeBytes = 1024L,
            )
            every { userRepository.save(any()) } answers { firstArg() }
            every { storageClient.generateGetUrl(newPhotoKey) } returns "https://url"

            // Act
            val result = userService.completePhotoUpload(request, userId)

            // Assert
            result.isRight() shouldBe true
            verify { userRepository.save(match { it.pictureKey == newPhotoKey }) }
        }
    }

    // ==================== removePhoto Tests ====================

    @Nested
    @DisplayName("removePhoto")
    inner class RemovePhotoTests {

        @Test
        @DisplayName("Should remove photo successfully when user has a photo")
        fun testRemovePhotoSuccess() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val pictureKey = "users/$userId/profile_picture"
            val user = TestDataFactory.createUser(userId = userId, pictureKey = pictureKey)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { storageClient.deleteFile(pictureKey) } returns Unit
            every { userRepository.save(any()) } answers { firstArg() }

            // Act
            val result = userService.removePhoto(userId)

            // Assert
            result.isRight() shouldBe true
            verify { storageClient.deleteFile(pictureKey) }
            verify { userRepository.save(match { it.pictureKey == null }) }
        }

        @Test
        @DisplayName("Should succeed when user has no photo (no S3 deletion)")
        fun testRemovePhotoWhenNoPhoto() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { userRepository.save(any()) } answers { firstArg() }

            // Act
            val result = userService.removePhoto(userId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 0) { storageClient.deleteFile(any()) }
            verify { userRepository.save(any()) }
        }

        @Test
        @DisplayName("Should return InternalError when user is not found")
        fun testRemovePhotoUserNotFound() {
            // Arrange
            val userId = IdGenerator.generateId("usr")

            every { userRepository.findById(userId) } returns Optional.empty()

            // Act
            val result = userService.removePhoto(userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()

            verify(exactly = 0) { storageClient.deleteFile(any()) }
            verify(exactly = 0) { userRepository.save(any()) }
        }

        @Test
        @DisplayName("Should return InternalError when storageClient throws exception")
        fun testRemovePhotoStorageException() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val pictureKey = "users/$userId/profile_picture"
            val user = TestDataFactory.createUser(userId = userId, pictureKey = pictureKey)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { storageClient.deleteFile(pictureKey) } throws RuntimeException("S3 delete failed")

            // Act
            val result = userService.removePhoto(userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should set pictureKey to null after removing photo")
        fun testRemovePhotoSetsPictureKeyToNull() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val pictureKey = "users/$userId/profile_picture"
            val user = TestDataFactory.createUser(userId = userId, pictureKey = pictureKey)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { storageClient.deleteFile(pictureKey) } returns Unit
            every { userRepository.save(any()) } answers { firstArg() }

            // Act
            userService.removePhoto(userId)

            // Assert
            verify { userRepository.save(match { it.pictureKey == null }) }
        }
    }

    // ==================== getUser Tests ====================

    @Nested
    @DisplayName("getUser")
    inner class GetUserTests {

        @Test
        @DisplayName("Should return user with photo URL when user has a photo")
        fun testGetUserWithPhoto() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val pictureKey = "users/$userId/profile_picture"
            val photoUrl = "https://s3.example.com/$pictureKey?presigned"
            val user = TestDataFactory.createUser(
                userId = userId,
                pictureKey = pictureKey,
                name = "Test User",
                emailAddress = "test@example.com",
            )

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { storageClient.generateGetUrl(pictureKey) } returns photoUrl

            // Act
            val result = userService.getUser(userId)

            // Assert
            result.isRight() shouldBe true
            val dto = result.getOrNull()
            dto shouldNotBe null
            dto?.userId shouldBe userId
            dto?.name shouldBe "Test User"
            dto?.emailAddress shouldBe "test@example.com"
            dto?.photoUrl shouldBe photoUrl

            verify { storageClient.generateGetUrl(pictureKey) }
        }

        @Test
        @DisplayName("Should return user with null photo URL when user has no photo")
        fun testGetUserWithoutPhoto() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val user = TestDataFactory.createUser(
                userId = userId,
                pictureKey = null,
                name = "No Photo User",
                emailAddress = "nophoto@example.com",
            )

            every { userRepository.findById(userId) } returns Optional.of(user)

            // Act
            val result = userService.getUser(userId)

            // Assert
            result.isRight() shouldBe true
            val dto = result.getOrNull()
            dto shouldNotBe null
            dto?.userId shouldBe userId
            dto?.photoUrl shouldBe null

            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
        }

        @Test
        @DisplayName("Should return InternalError when user is not found")
        fun testGetUserNotFound() {
            // Arrange
            val userId = IdGenerator.generateId("usr")

            every { userRepository.findById(userId) } returns Optional.empty()

            // Act
            val result = userService.getUser(userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should return InternalError when userRepository throws exception")
        fun testGetUserRepositoryException() {
            // Arrange
            val userId = IdGenerator.generateId("usr")

            every { userRepository.findById(userId) } throws RuntimeException("Database error")

            // Act
            val result = userService.getUser(userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should return InternalError when storageClient throws exception")
        fun testGetUserStorageException() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val pictureKey = "users/$userId/profile_picture"
            val user = TestDataFactory.createUser(userId = userId, pictureKey = pictureKey)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { storageClient.generateGetUrl(pictureKey) } throws RuntimeException("S3 error")

            // Act
            val result = userService.getUser(userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }
    }

    // ==================== deleteAccount Tests ====================

    @Nested
    @DisplayName("deleteAccount")
    inner class DeleteAccountTests {

        @Test
        @DisplayName("Should delete account with no projects and no recordings")
        fun testDeleteAccountNoProjectsNoRecordings() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { projectRepository.findAllByOwnerId(userId) } returns emptyList()
            every { projectRepository.findAllByUserId(userId) } returns emptyList()
            every { recordingRepository.findAllByUserId(userId) } returns emptyList()
            every { userRepository.delete(user) } returns Unit

            // Act
            val result = userService.deleteAccount(userId)

            // Assert
            result.isRight() shouldBe true
            verify { userRepository.findById(userId) }
            verify { projectRepository.findAllByOwnerId(userId) }
            verify { projectRepository.findAllByUserId(userId) }
            verify { recordingRepository.findAllByUserId(userId) }
            verify { userRepository.delete(user) }
        }

        @Test
        @DisplayName("Should delete owned projects via projectService")
        fun testDeleteAccountDeletesOwnedProjects() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)
            val ownedProject = TestDataFactory.createProject(ownerId = userId)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { projectRepository.findAllByOwnerId(userId) } returns listOf(ownedProject)
            every { projectService.deleteProject(ownedProject.projectId, userId) } returns Either.Right(Unit)
            every { projectRepository.findAllByUserId(userId) } returns emptyList()
            every { recordingRepository.findAllByUserId(userId) } returns emptyList()
            every { userRepository.delete(user) } returns Unit

            // Act
            val result = userService.deleteAccount(userId)

            // Assert
            result.isRight() shouldBe true
            verify { projectService.deleteProject(ownedProject.projectId, userId) }
        }

        @Test
        @DisplayName("Should remove user from participating projects")
        fun testDeleteAccountLeavesParticipatingProjects() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val otherUserId = IdGenerator.generateId("usr")
            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)
            val participatingProject = TestDataFactory.createProject(
                ownerId = otherUserId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = otherUserId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.EDITOR),
                ),
            )

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { projectRepository.findAllByOwnerId(userId) } returns emptyList()
            every { projectRepository.findAllByUserId(userId) } returns listOf(participatingProject)
            every { projectRepository.save(any()) } answers { firstArg() }
            every { recordingRepository.findAllByUserId(userId) } returns emptyList()
            every { userRepository.delete(user) } returns Unit

            // Act
            val result = userService.deleteAccount(userId)

            // Assert
            result.isRight() shouldBe true
            verify { projectRepository.save(match { project ->
                project.users.none { it.userId == userId }
            }) }
        }

        @Test
        @DisplayName("Should delete orphaned recordings (recordings without projectId)")
        fun testDeleteAccountDeletesOrphanedRecordings() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)
            val orphanedRecording = TestDataFactory.createRecording(
                userId = userId,
                projectId = null,
            )

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { projectRepository.findAllByOwnerId(userId) } returns emptyList()
            every { projectRepository.findAllByUserId(userId) } returns emptyList()
            every { recordingRepository.findAllByUserId(userId) } returns listOf(orphanedRecording)
            every { recordingService.deleteRecording(orphanedRecording.recordingId, userId) } returns Either.Right(Unit)
            every { userRepository.delete(user) } returns Unit

            // Act
            val result = userService.deleteAccount(userId)

            // Assert
            result.isRight() shouldBe true
            verify { recordingService.deleteRecording(orphanedRecording.recordingId, userId) }
        }

        @Test
        @DisplayName("Should NOT delete recordings that belong to a project")
        fun testDeleteAccountDoesNotDeleteProjectRecordings() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)
            val projectRecording = TestDataFactory.createRecording(
                userId = userId,
                projectId = projectId, // Has a projectId, so NOT orphaned
            )

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { projectRepository.findAllByOwnerId(userId) } returns emptyList()
            every { projectRepository.findAllByUserId(userId) } returns emptyList()
            every { recordingRepository.findAllByUserId(userId) } returns listOf(projectRecording)
            every { userRepository.delete(user) } returns Unit

            // Act
            val result = userService.deleteAccount(userId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 0) { recordingService.deleteRecording(any(), any()) }
        }

        @Test
        @DisplayName("Should delete user's profile photo from S3")
        fun testDeleteAccountDeletesProfilePhoto() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val pictureKey = "users/$userId/profile_picture"
            val user = TestDataFactory.createUser(userId = userId, pictureKey = pictureKey)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { projectRepository.findAllByOwnerId(userId) } returns emptyList()
            every { projectRepository.findAllByUserId(userId) } returns emptyList()
            every { recordingRepository.findAllByUserId(userId) } returns emptyList()
            every { storageClient.deleteFile(pictureKey) } returns Unit
            every { userRepository.delete(user) } returns Unit

            // Act
            val result = userService.deleteAccount(userId)

            // Assert
            result.isRight() shouldBe true
            verify { storageClient.deleteFile(pictureKey) }
        }

        @Test
        @DisplayName("Should NOT call storageClient.deleteFile when user has no photo")
        fun testDeleteAccountNoPhotoNoS3Delete() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { projectRepository.findAllByOwnerId(userId) } returns emptyList()
            every { projectRepository.findAllByUserId(userId) } returns emptyList()
            every { recordingRepository.findAllByUserId(userId) } returns emptyList()
            every { userRepository.delete(user) } returns Unit

            // Act
            val result = userService.deleteAccount(userId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 0) { storageClient.deleteFile(any()) }
        }

        @Test
        @DisplayName("Should return InternalError when user is not found")
        fun testDeleteAccountUserNotFound() {
            // Arrange
            val userId = IdGenerator.generateId("usr")

            every { userRepository.findById(userId) } returns Optional.empty()

            // Act
            val result = userService.deleteAccount(userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()

            verify(exactly = 0) { projectRepository.findAllByOwnerId(any()) }
            verify(exactly = 0) { userRepository.delete(any()) }
        }

        @Test
        @DisplayName("Should return InternalError when projectService.deleteProject fails")
        fun testDeleteAccountProjectDeletionFails() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)
            val ownedProject = TestDataFactory.createProject(ownerId = userId)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { projectRepository.findAllByOwnerId(userId) } returns listOf(ownedProject)
            every { projectService.deleteProject(ownedProject.projectId, userId) } returns Either.Left(
                ResourceError.InternalError("Failed to delete project")
            )

            // Act
            val result = userService.deleteAccount(userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()

            verify(exactly = 0) { userRepository.delete(any()) }
        }

        @Test
        @DisplayName("Should continue even when orphaned recording deletion fails (logs warning)")
        fun testDeleteAccountContinuesOnRecordingDeletionFailure() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)
            val orphanedRecording = TestDataFactory.createRecording(
                userId = userId,
                projectId = null,
            )

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { projectRepository.findAllByOwnerId(userId) } returns emptyList()
            every { projectRepository.findAllByUserId(userId) } returns emptyList()
            every { recordingRepository.findAllByUserId(userId) } returns listOf(orphanedRecording)
            every { recordingService.deleteRecording(orphanedRecording.recordingId, userId) } returns Either.Left(
                ResourceError.InternalError("Failed to delete recording")
            )
            every { userRepository.delete(user) } returns Unit

            // Act
            val result = userService.deleteAccount(userId)

            // Assert - should still succeed despite recording deletion failure
            result.isRight() shouldBe true
            verify { recordingService.deleteRecording(orphanedRecording.recordingId, userId) }
            verify { userRepository.delete(user) }
        }

        @Test
        @DisplayName("Should delete multiple owned projects")
        fun testDeleteAccountMultipleOwnedProjects() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)
            val project1 = TestDataFactory.createProject(ownerId = userId)
            val project2 = TestDataFactory.createProject(ownerId = userId)
            val project3 = TestDataFactory.createProject(ownerId = userId)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { projectRepository.findAllByOwnerId(userId) } returns listOf(project1, project2, project3)
            every { projectService.deleteProject(any(), userId) } returns Either.Right(Unit)
            every { projectRepository.findAllByUserId(userId) } returns emptyList()
            every { recordingRepository.findAllByUserId(userId) } returns emptyList()
            every { userRepository.delete(user) } returns Unit

            // Act
            val result = userService.deleteAccount(userId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 3) { projectService.deleteProject(any(), userId) }
        }

        @Test
        @DisplayName("Should handle complex scenario with owned projects, participating projects, and orphaned recordings")
        fun testDeleteAccountComplexScenario() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val otherUserId = IdGenerator.generateId("usr")
            val pictureKey = "users/$userId/profile_picture"
            val user = TestDataFactory.createUser(userId = userId, pictureKey = pictureKey)

            val ownedProject = TestDataFactory.createProject(ownerId = userId)
            val participatingProject = TestDataFactory.createProject(
                ownerId = otherUserId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = otherUserId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.VIEWER),
                ),
            )
            val orphanedRecording = TestDataFactory.createRecording(userId = userId, projectId = null)

            every { userRepository.findById(userId) } returns Optional.of(user)
            every { projectRepository.findAllByOwnerId(userId) } returns listOf(ownedProject)
            every { projectService.deleteProject(ownedProject.projectId, userId) } returns Either.Right(Unit)
            every { projectRepository.findAllByUserId(userId) } returns listOf(participatingProject)
            every { projectRepository.save(any()) } answers { firstArg() }
            every { recordingRepository.findAllByUserId(userId) } returns listOf(orphanedRecording)
            every { recordingService.deleteRecording(orphanedRecording.recordingId, userId) } returns Either.Right(Unit)
            every { storageClient.deleteFile(pictureKey) } returns Unit
            every { userRepository.delete(user) } returns Unit

            // Act
            val result = userService.deleteAccount(userId)

            // Assert
            result.isRight() shouldBe true
            verify { projectService.deleteProject(ownedProject.projectId, userId) }
            verify { projectRepository.save(match { it.users.none { u -> u.userId == userId } }) }
            verify { recordingService.deleteRecording(orphanedRecording.recordingId, userId) }
            verify { storageClient.deleteFile(pictureKey) }
            verify { userRepository.delete(user) }
        }

        @Test
        @DisplayName("Should return InternalError when userRepository throws exception")
        fun testDeleteAccountRepositoryException() {
            // Arrange
            val userId = IdGenerator.generateId("usr")

            every { userRepository.findById(userId) } throws RuntimeException("Database error")

            // Act
            val result = userService.deleteAccount(userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }
    }
}


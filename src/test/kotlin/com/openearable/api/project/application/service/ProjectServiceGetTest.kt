package com.openearable.api.project.application.service

import com.openearable.api.common.BaseServiceTest
import com.openearable.api.common.TestDataFactory
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.infrastructure.BaseServiceTest
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.user.interfaces.out.UserRepository
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.util.Optional

@DisplayName("ProjectService - Get Tests")
class ProjectServiceGetTest : BaseServiceTest() {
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

    @Test
    @DisplayName("Should successfully retrieve all projects for a user")
    fun testGetAllProjectsSuccess() {
        // Arrange
        val userId = IdGenerator.generateId("usr")
        val project1 = ProjectEntity(
            projectId = IdGenerator.generateId("prj"),
            projectName = "Project 1",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )
        val project2 = ProjectEntity(
            projectId = IdGenerator.generateId("prj"),
            projectName = "Project 2",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )
        val project3 = ProjectEntity(
            projectId = IdGenerator.generateId("prj"),
            projectName = "Project 3",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findAllByUserId(userId) } returns listOf(project1, project2, project3)

        // Act
        val result = projectService.getAllProjects(userId)

        // Assert
        result.isRight() shouldBe true
        val projects = result.getOrNull()
        projects shouldNotBe null
        projects?.size shouldBe 3

        // Verify repository was called
        verify { projectRepository.findAllByUserId(userId) }
    }

    @Test
    @DisplayName("Should return empty list when user has no projects")
    fun testGetAllProjectsEmptyList() {
        // Arrange
        val userId = IdGenerator.generateId("usr")
        every { projectRepository.findAllByUserId(userId) } returns emptyList()

        // Act
        val result = projectService.getAllProjects(userId)

        // Assert
        result.isRight() shouldBe true
        val projects = result.getOrNull()
        projects?.size shouldBe 0
        verify { projectRepository.findAllByUserId(userId) }
    }

    @Test
    @DisplayName("Should successfully retrieve a specific project by ID")
    fun testGetProjectByIdSuccess() {
        // Arrange
        val userId = IdGenerator.generateId("usr")
        val projectId = IdGenerator.generateId("prj")
        val project = ProjectEntity(
            projectId = projectId,
            projectName = "Retrieve Test Project",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findById(projectId) } returns Optional.of(project)
        every { recordingRepository.findAllById(any()) } returns emptyList()

        // Act
        val result = projectService.getProject(projectId)

        // Assert
        result.isRight() shouldBe true
        val retrievedProject = result.getOrNull()
        retrievedProject shouldNotBe null
        retrievedProject?.projectId shouldBe projectId
        retrievedProject?.name shouldBe "Retrieve Test Project"
        verify { projectRepository.findById(projectId) }
    }

    @Test
    @DisplayName("Should return error when retrieving non-existent project")
    fun testGetProjectNotFoundError() {
        // Arrange
        val nonExistentProjectId = IdGenerator.generateId("prj")
        every { projectRepository.findById(nonExistentProjectId) } returns Optional.empty()

        // Act
        val result = projectService.getProject(nonExistentProjectId)

        // Assert
        result.isLeft() shouldBe true
        verify { projectRepository.findById(nonExistentProjectId) }
    }

    // ==================== Detailed getProjectUsers Tests ====================

    @Nested
    @DisplayName("getProjectUsers - Detailed Tests")
    inner class GetProjectUsersDetailedTests {

        @Test
        @DisplayName("Should filter out user when userRepository returns empty Optional (user not found)")
        fun testGetProjectUsersFiltersOutMissingUser() {
            // Arrange
            val projectId = IdGenerator.generateId("prj")
            val existingUserId = IdGenerator.generateId("usr")
            val missingUserId = IdGenerator.generateId("usr")

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = existingUserId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = existingUserId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = missingUserId, role = ProjectEntity.ProjectRole.EDITOR),
                ),
            )

            val existingUser = TestDataFactory.createUser(userId = existingUserId, pictureKey = null)

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { userRepository.findById(existingUserId) } returns Optional.of(existingUser)
            every { userRepository.findById(missingUserId) } returns Optional.empty()

            // Act
            val result = projectService.getProjectUsers(projectId)

            // Assert
            result.isRight() shouldBe true
            val users = result.getOrNull()
            users shouldNotBe null
            users?.size shouldBe 1
            users?.first()?.userId shouldBe existingUserId

            verify { userRepository.findById(existingUserId) }
            verify { userRepository.findById(missingUserId) }
        }

        @Test
        @DisplayName("Should include pictureUrl when user has pictureKey set")
        fun testGetProjectUsersWithPictureKey() {
            // Arrange
            val projectId = IdGenerator.generateId("prj")
            val userId = IdGenerator.generateId("usr")
            val pictureKey = "users/$userId/profile.jpg"
            val expectedPictureUrl = "https://s3.example.com/$pictureKey?presigned"

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = userId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER),
                ),
            )

            val user = TestDataFactory.createUser(userId = userId, pictureKey = pictureKey)

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { userRepository.findById(userId) } returns Optional.of(user)
            every { storageClient.generateGetUrl(pictureKey) } returns expectedPictureUrl

            // Act
            val result = projectService.getProjectUsers(projectId)

            // Assert
            result.isRight() shouldBe true
            val users = result.getOrNull()
            users shouldNotBe null
            users?.size shouldBe 1
            users?.first()?.pictureUrl shouldBe expectedPictureUrl
            users?.first()?.userId shouldBe userId

            verify { storageClient.generateGetUrl(pictureKey) }
        }

        @Test
        @DisplayName("Should return null pictureUrl when user has no pictureKey")
        fun testGetProjectUsersWithoutPictureKey() {
            // Arrange
            val projectId = IdGenerator.generateId("prj")
            val userId = IdGenerator.generateId("usr")

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = userId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER),
                ),
            )

            val user = TestDataFactory.createUser(userId = userId, pictureKey = null)

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { userRepository.findById(userId) } returns Optional.of(user)

            // Act
            val result = projectService.getProjectUsers(projectId)

            // Assert
            result.isRight() shouldBe true
            val users = result.getOrNull()
            users shouldNotBe null
            users?.size shouldBe 1
            users?.first()?.pictureUrl shouldBe null
            users?.first()?.userId shouldBe userId
            users?.first()?.name shouldBe user.name
            users?.first()?.emailAddress shouldBe user.emailAddress
        }
    }

    // ==================== Detailed getProject Tests ====================

    @Nested
    @DisplayName("getProject - Detailed Tests")
    inner class GetProjectDetailedTests {

        @Test
        @DisplayName("Should generate thumbnailUrl for recordings with thumbnailKey present")
        fun testGetProjectRecordingsWithThumbnailKey() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val thumbnailKey = "recordings/$recordingId/thumbnail.jpg"
            val expectedThumbnailUrl = "https://s3.example.com/$thumbnailKey?presigned"

            val recording = TestDataFactory.createRecording(
                recordingId = recordingId,
                projectId = projectId,
                userId = userId,
                thumbnailKey = thumbnailKey,
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = userId,
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)
            every { storageClient.generateGetUrl(thumbnailKey) } returns expectedThumbnailUrl

            // Act
            val result = projectService.getProject(projectId)

            // Assert
            result.isRight() shouldBe true
            val dto = result.getOrNull()
            dto shouldNotBe null
            dto?.recordings?.size shouldBe 1
            dto?.recordings?.first()?.thumbnailUrl shouldBe expectedThumbnailUrl
            dto?.recordings?.first()?.recordingId shouldBe recordingId

            verify { storageClient.generateGetUrl(thumbnailKey) }
        }

        @Test
        @DisplayName("Should return null thumbnailUrl for recordings without thumbnailKey")
        fun testGetProjectRecordingsWithoutThumbnailKey() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")

            val recording = TestDataFactory.createRecording(
                recordingId = recordingId,
                projectId = projectId,
                userId = userId,
                thumbnailKey = null,
            )

            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = userId,
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } returns listOf(recording)

            // Act
            val result = projectService.getProject(projectId)

            // Assert
            result.isRight() shouldBe true
            val dto = result.getOrNull()
            dto shouldNotBe null
            dto?.recordings?.size shouldBe 1
            dto?.recordings?.first()?.thumbnailUrl shouldBe null
            dto?.recordings?.first()?.recordingId shouldBe recordingId
        }
    }

    // ==================== Exception Handling Tests ====================

    @Nested
    @DisplayName("Exception Handling")
    inner class ExceptionHandling {

        @Test
        @DisplayName("Should return InternalError when getAllProjects throws exception")
        fun testGetAllProjectsThrowsException() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            every { projectRepository.findAllByUserId(userId) } throws RuntimeException("Database unavailable")

            // Act
            val result = projectService.getAllProjects(userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should return InternalError when getProject findById throws exception")
        fun testGetProjectFindByIdThrowsException() {
            // Arrange
            val projectId = IdGenerator.generateId("prj")
            every { projectRepository.findById(projectId) } throws RuntimeException("Database connection failed")

            // Act
            val result = projectService.getProject(projectId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should return InternalError when getProject recording fetch throws exception")
        fun testGetProjectRecordingFetchThrowsException() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val recordingId = IdGenerator.generateId("rcd")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = userId,
                recordingIds = listOf(recordingId),
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { recordingRepository.findAllById(listOf(recordingId)) } throws RuntimeException("Recording fetch failed")

            // Act
            val result = projectService.getProject(projectId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should return InternalError when getProjectUsers findById throws exception")
        fun testGetProjectUsersFindByIdThrowsException() {
            // Arrange
            val projectId = IdGenerator.generateId("prj")
            every { projectRepository.findById(projectId) } throws RuntimeException("Database error")

            // Act
            val result = projectService.getProjectUsers(projectId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should return InternalError when getProjectUsers userRepository throws exception")
        fun testGetProjectUsersUserFetchThrowsException() {
            // Arrange
            val projectId = IdGenerator.generateId("prj")
            val userId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(
                projectId = projectId,
                ownerId = userId,
            )

            every { projectRepository.findById(projectId) } returns Optional.of(project)
            every { userRepository.findById(userId) } throws RuntimeException("User fetch failed")

            // Act
            val result = projectService.getProjectUsers(projectId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }
    }
}

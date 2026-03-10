package com.openearable.api.project.application.service

import com.openearable.api.infrastructure.BaseServiceTest
import com.openearable.api.common.BaseServiceTest
import com.openearable.api.common.TestDataFactory
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.project.model.http.CreateProjectRequest
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.user.interfaces.out.UserRepository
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

@DisplayName("ProjectService - Create Tests")
class ProjectServiceCreateTest : BaseServiceTest() {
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

    private fun setupNoDuplicateProjects(userId: String) {
        every { projectRepository.findAllByUserId(userId) } returns emptyList()
    }

    private fun setupExistingProject(userId: String, projectName: String): ProjectEntity {
        val existing = TestDataFactory.createProject(
            ownerId = userId,
            projectName = projectName,
        )
        every { projectRepository.findAllByUserId(userId) } returns listOf(existing)
        return existing
    }

    private fun setupSaveReturnsInput() {
        every { projectRepository.save(any()) } answers {
            firstArg<ProjectEntity>()
        }
    }

    // ==================== Successful Creation ====================

    @Nested
    @DisplayName("Successful Creation")
    inner class SuccessfulCreation {

        @Test
        @DisplayName("Should successfully create a new project")
        fun testCreateProjectSuccess() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val projectName = "New Test Project"
            val request = CreateProjectRequest(name = projectName)

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
            val dto = result.getOrNull()
            dto shouldNotBe null
            dto?.name shouldBe projectName
            dto?.ownerId shouldBe userId
            dto?.projectId?.isNotBlank() shouldBe true
        }

        @Test
        @DisplayName("Should set ownerId to requesting user")
        fun testCreateProjectSetsOwner() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = faker.company.industry())

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.ownerId shouldBe userId
        }

        @Test
        @DisplayName("Should initialize users list with single OWNER entry for the requesting user")
        fun testCreateProjectInitializesOwnerInUsersList() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = faker.company.industry())

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
            val dto = result.getOrNull()
            dto?.users?.size shouldBe 1
            dto?.users?.get(0)?.userId shouldBe userId
            dto?.users?.get(0)?.role shouldBe ProjectEntity.ProjectRole.OWNER
        }

        @Test
        @DisplayName("Should return project with empty recordings list")
        fun testCreateProjectEmptyRecordings() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = faker.company.industry())

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.recordings shouldBe emptyList()
        }

        @Test
        @DisplayName("Should generate unique project IDs for different projects")
        fun testCreateProjectGeneratesUniqueIds() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request1 = CreateProjectRequest(name = faker.name.firstName())
            val request2 = CreateProjectRequest(name = faker.name.lastName())

            every { projectRepository.findAllByUserId(userId) } returns emptyList()
            setupSaveReturnsInput()

            // Act
            val result1 = projectService.createProject(request1, userId)
            val result2 = projectService.createProject(request2, userId)

            // Assert
            val id1 = result1.getOrNull()?.projectId!!
            val id2 = result2.getOrNull()?.projectId!!
            id1 shouldNotBe id2
        }

        @Test
        @DisplayName("Should generate project ID with 'prj' prefix")
        fun testCreateProjectIdHasCorrectPrefix() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "Prefix Check Project")

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.projectId?.startsWith("prj_") shouldBe true
        }

        @Test
        @DisplayName("Should allow same project name for different users")
        fun testCreateProjectSameNameDifferentUsers() {
            // Arrange
            val projectName = "Shared Project Name"
            val request = CreateProjectRequest(name = projectName)
            val userId1 = IdGenerator.generateId("usr")
            val userId2 = IdGenerator.generateId("usr")

            every { projectRepository.findAllByUserId(userId1) } returns emptyList()
            every { projectRepository.findAllByUserId(userId2) } returns emptyList()
            setupSaveReturnsInput()

            // Act
            val result1 = projectService.createProject(request, userId1)
            val result2 = projectService.createProject(request, userId2)

            // Assert
            result1.isRight() shouldBe true
            result2.isRight() shouldBe true
        }

        @Test
        @DisplayName("Should handle special characters in project name")
        fun testCreateProjectWithSpecialCharacterName() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val specialName = "Project!@#\$%^&*()"
            val request = CreateProjectRequest(name = specialName)

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.name shouldBe specialName
        }

        @Test
        @DisplayName("Should handle very long project names")
        fun testCreateProjectWithLongName() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val longName = "A".repeat(100) + " Project"
            val request = CreateProjectRequest(name = longName)

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.name shouldBe longName
        }

        @Test
        @DisplayName("Should initialize recordingIds as empty list in saved entity")
        fun testCreateProjectEntityHasEmptyRecordingIds() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "Recording IDs Check")

            setupNoDuplicateProjects(userId)
            every { projectRepository.save(any()) } answers {
                val entity = firstArg<ProjectEntity>()
                entity.recordingIds shouldBe emptyList()
                entity
            }

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
        }
    }

    // ==================== Duplicate Name Validation ====================

    @Nested
    @DisplayName("Duplicate Name Validation")
    inner class DuplicateNameValidation {

        @Test
        @DisplayName("Should return ConflictError when project with same name exists for user")
        fun testCreateProjectDuplicateNameError() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val projectName = "Duplicate Project"
            val request = CreateProjectRequest(name = projectName)

            setupExistingProject(userId, projectName)

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.ConflictError>()
        }

        @Test
        @DisplayName("Should include project name in ConflictError message")
        fun testCreateProjectDuplicateNameErrorMessage() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val projectName = "My Duplicate"
            val request = CreateProjectRequest(name = projectName)

            setupExistingProject(userId, projectName)

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isLeft() shouldBe true
            val error = result.leftOrNull()
            error.shouldBeInstanceOf<ResourceError.ConflictError>()
            error.message shouldContain projectName
        }

        @Test
        @DisplayName("Should include userId context in ConflictError message")
        fun testCreateProjectDuplicateNameErrorContainsUserId() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val projectName = "Duplicate With UserId"
            val request = CreateProjectRequest(name = projectName)

            setupExistingProject(userId, projectName)

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isLeft() shouldBe true
            val error = result.leftOrNull()
            error.shouldBeInstanceOf<ResourceError.ConflictError>()
            error.message shouldContain userId
        }

        @Test
        @DisplayName("Should not call save when duplicate name is detected")
        fun testCreateProjectDuplicateNameDoesNotSave() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val projectName = "No Save Duplicate"
            val request = CreateProjectRequest(name = projectName)

            setupExistingProject(userId, projectName)

            // Act
            projectService.createProject(request, userId)

            // Assert
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("Should detect duplicate via exact name match from findAllByUserId results")
        fun testDuplicateDetectionUsesExactNameMatch() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val existingProject = TestDataFactory.createProject(
                ownerId = userId,
                projectName = "My Project",
            )

            every { projectRepository.findAllByUserId(userId) } returns listOf(existingProject)
            setupSaveReturnsInput()

            // "My Project 2" differs from "My Project" — should succeed
            val request = CreateProjectRequest(name = "My Project 2")

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
        }

        @Test
        @DisplayName("Should detect duplicate among multiple existing projects")
        fun testDuplicateDetectionAmongMultipleProjects() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val project1 = TestDataFactory.createProject(ownerId = userId, projectName = "Alpha")
            val project2 = TestDataFactory.createProject(ownerId = userId, projectName = "Beta")
            val project3 = TestDataFactory.createProject(ownerId = userId, projectName = "Gamma")

            every { projectRepository.findAllByUserId(userId) } returns listOf(project1, project2, project3)

            val request = CreateProjectRequest(name = "Beta")

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.ConflictError>()
        }

        @Test
        @DisplayName("Should allow creation when existing projects have different names")
        fun testNoDuplicateAmongDifferentNames() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val project1 = TestDataFactory.createProject(ownerId = userId, projectName = "Alpha")
            val project2 = TestDataFactory.createProject(ownerId = userId, projectName = "Beta")

            every { projectRepository.findAllByUserId(userId) } returns listOf(project1, project2)
            setupSaveReturnsInput()

            val request = CreateProjectRequest(name = "Gamma")

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.name shouldBe "Gamma"
        }

        @Test
        @DisplayName("Should treat name comparison as case-sensitive for duplicate detection")
        fun testDuplicateDetectionIsCaseSensitive() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val existingProject = TestDataFactory.createProject(
                ownerId = userId,
                projectName = "My Project",
            )

            every { projectRepository.findAllByUserId(userId) } returns listOf(existingProject)
            setupSaveReturnsInput()

            // "my project" differs in case from "My Project" — == is case-sensitive
            val request = CreateProjectRequest(name = "my project")

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
        }
    }

    // ==================== Exception Handling ====================

    @Nested
    @DisplayName("Exception Handling")
    inner class ExceptionHandling {

        @Test
        @DisplayName("Should return InternalError when findAllByUserId throws exception")
        fun testCreateProjectFindAllThrowsException() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "Exception Project")

            every { projectRepository.findAllByUserId(userId) } throws RuntimeException("DB connection failed")

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should return InternalError when repository save throws exception")
        fun testCreateProjectSaveThrowsException() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "Save Fail Project")

            setupNoDuplicateProjects(userId)
            every { projectRepository.save(any()) } throws RuntimeException("Save failed")

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should return InternalError when save throws IllegalArgumentException")
        fun testCreateProjectSaveThrowsIllegalArgument() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "")

            setupNoDuplicateProjects(userId)
            every { projectRepository.save(any()) } throws IllegalArgumentException("Project name cannot be blank")

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
        }

        @Test
        @DisplayName("Should map any caught exception to InternalError with default message")
        fun testCreateProjectExceptionMappedToInternalError() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "NullPointer Project")

            every { projectRepository.findAllByUserId(userId) } throws NullPointerException("unexpected null")

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isLeft() shouldBe true
            val error = result.leftOrNull()
            error.shouldBeInstanceOf<ResourceError.InternalError>()
            error.message shouldBe "An internal server error occurred"
        }
    }

    // ==================== Repository Interactions ====================

    @Nested
    @DisplayName("Repository Interactions")
    inner class RepositoryInteractions {

        @Test
        @DisplayName("Should call findAllByUserId for duplicate check before saving")
        fun testCreateProjectCallsFindAllByUserId() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "Repo Interaction Project")

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            projectService.createProject(request, userId)

            // Assert
            verify(exactly = 1) { projectRepository.findAllByUserId(userId) }
        }

        @Test
        @DisplayName("Should call repository save exactly once on success")
        fun testCreateProjectCallsSaveOnce() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "Single Save Project")

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            projectService.createProject(request, userId)

            // Assert
            verify(exactly = 1) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("Should pass correctly mapped entity to repository save")
        fun testCreateProjectPassesCorrectEntityToSave() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val projectName = "Mapped Entity Project"
            val request = CreateProjectRequest(name = projectName)

            setupNoDuplicateProjects(userId)
            every { projectRepository.save(any()) } answers {
                val entity = firstArg<ProjectEntity>()
                entity.projectName shouldBe projectName
                entity.ownerId shouldBe userId
                entity.users.size shouldBe 1
                entity.users[0].userId shouldBe userId
                entity.users[0].role shouldBe ProjectEntity.ProjectRole.OWNER
                entity.recordingIds shouldBe emptyList()
                entity
            }

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 1) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("Should not interact with recordingRepository during creation")
        fun testCreateProjectDoesNotTouchRecordingRepository() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "No Recording Interaction")

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            projectService.createProject(request, userId)

            // Assert
            verify(exactly = 0) { recordingRepository.findAllById(any()) }
        }

        @Test
        @DisplayName("Should not interact with storageClient during creation")
        fun testCreateProjectDoesNotTouchStorageClient() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "No Storage Interaction")

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            projectService.createProject(request, userId)

            // Assert
            verify(exactly = 0) { storageClient.generateGetUrl(any()) }
            verify(exactly = 0) { storageClient.deleteFile(any()) }
        }

        @Test
        @DisplayName("Should not interact with userRepository during creation")
        fun testCreateProjectDoesNotTouchUserRepository() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "No User Repo Interaction")

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            projectService.createProject(request, userId)

            // Assert
            verify(exactly = 0) { userRepository.findByEmailAddress(any()) }
        }
    }

    // ==================== Ownership & Role Assignment ====================

    @Nested
    @DisplayName("Ownership and Role Assignment")
    inner class OwnershipAndRoleAssignment {

        @Test
        @DisplayName("Should assign OWNER role (not EDITOR or VIEWER) to the creating user")
        fun testCreateProjectAssignsOwnerRole() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "Owner Role Project")

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
            val user = result.getOrNull()?.users?.get(0)
            user?.role shouldBe ProjectEntity.ProjectRole.OWNER
            user?.role shouldNotBe ProjectEntity.ProjectRole.EDITOR
            user?.role shouldNotBe ProjectEntity.ProjectRole.VIEWER
        }

        @Test
        @DisplayName("Should set ownerId field on the entity to match the requesting userId")
        fun testCreateProjectOwnerIdMatchesUserId() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "OwnerId Match")

            setupNoDuplicateProjects(userId)
            every { projectRepository.save(any()) } answers {
                val entity = firstArg<ProjectEntity>()
                entity.ownerId shouldBe userId
                entity
            }

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.ownerId shouldBe userId
        }

        @Test
        @DisplayName("Should not add any additional users besides the owner")
        fun testCreateProjectOnlySingleUser() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "Single User Only")

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.users?.size shouldBe 1
        }
    }

    // ==================== Edge Cases ====================

    @Nested
    @DisplayName("Edge Cases")
    inner class EdgeCases {

        @Test
        @DisplayName("Should handle whitespace-only project name (no service-level blank validation)")
        fun testCreateProjectWithWhitespaceOnlyName() {
            // Arrange — @NotBlank on CreateProjectRequest is controller-level; service has no blank check
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "   ")

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.name shouldBe "   "
        }

        @Test
        @DisplayName("Should handle Unicode characters in project name")
        fun testCreateProjectWithUnicodeName() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val unicodeName = "Projekt 日本語 Проект 🎧"
            val request = CreateProjectRequest(name = unicodeName)

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.name shouldBe unicodeName
        }

        @Test
        @DisplayName("Should handle empty string project name at service level without error")
        fun testCreateProjectWithEmptyStringName() {
            // Arrange — service does not validate blank; it passes through to save
            val userId = IdGenerator.generateId("usr")
            val request = CreateProjectRequest(name = "")

            setupNoDuplicateProjects(userId)
            setupSaveReturnsInput()

            // Act
            val result = projectService.createProject(request, userId)

            // Assert
            result.isRight() shouldBe true
            result.getOrNull()?.name shouldBe ""
        }
    }
}

package com.openearable.api.project.application.service

import com.openearable.api.common.BaseServiceTest
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.project.model.http.CreateProjectRequest
import com.openearable.api.project.model.http.UpdateProjectRequest
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.user.interfaces.out.UserRepository
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.util.Optional
import java.util.UUID

@DisplayName("ProjectService CRUD Tests")
class ProjectServiceTest : BaseServiceTest() {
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

    private fun setupSuccessfulProjectCreationMocks(
        request: CreateProjectRequest,
        userId: String,
        projectId: String = UUID.randomUUID().toString()
    ): ProjectEntity {
        val createdProject = ProjectEntity(
            projectId = projectId,
            projectName = request.name,
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findAllByUserId(userId) } returns emptyList()
        every { projectRepository.save(any()) } returns createdProject

        return createdProject
    }

    @Test
    @DisplayName("Should successfully create a new project")
    fun testCreateProjectSuccess() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val createRequest = CreateProjectRequest(name = "New Test Project")
        setupSuccessfulProjectCreationMocks(createRequest, userId)

        // Act
        val result = projectService.createProject(createRequest, userId)

        // Assert
        result.isRight() shouldBe true
        val projectDto = result.getOrNull()
        projectDto shouldNotBe null
        projectDto?.name shouldBe "New Test Project"
        projectDto?.ownerId shouldBe userId
        projectDto?.projectId?.isNotBlank() shouldBe true
    }

    @Test
    @DisplayName("Should return error when creating project with duplicate name for same user")
    fun testCreateProjectDuplicateNameError() {
        // Arrange
        val projectName = "Duplicate Project"
        val createRequest = CreateProjectRequest(name = projectName)
        val userId = "user-" + UUID.randomUUID().toString()

        val existingProject = ProjectEntity(
            projectId = UUID.randomUUID().toString(),
            projectName = projectName,
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findAllByUserId(userId) } returns listOf(existingProject)

        // Act
        val result = projectService.createProject(createRequest, userId)

        // Assert
        result.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should allow same project name for different users")
    fun testCreateProjectSameNameDifferentUsers() {
        // Arrange
        val projectName = "Shared Project Name"
        val createRequest = CreateProjectRequest(name = projectName)
        val userId1 = "user-" + UUID.randomUUID().toString()
        val userId2 = "user-" + UUID.randomUUID().toString()

        setupSuccessfulProjectCreationMocks(createRequest, userId1)
        setupSuccessfulProjectCreationMocks(createRequest, userId2)

        // Act
        val result1 = projectService.createProject(createRequest, userId1)
        val result2 = projectService.createProject(createRequest, userId2)

        // Assert
        result1.isRight() shouldBe true
        result2.isRight() shouldBe true
    }

    @Test
    @DisplayName("Should return error when creating project with blank name")
    fun testCreateProjectBlankNameError() {
        // Arrange
        val createRequest = CreateProjectRequest(name = "")
        val userId = "user-" + UUID.randomUUID().toString()

        every { projectRepository.findAllByUserId(userId) } returns emptyList()
        every { projectRepository.save(any()) } throws IllegalArgumentException("Project name cannot be blank")

        // Act
        val result = projectService.createProject(createRequest, userId)

        // Assert
        result.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should successfully retrieve all projects for a user")
    fun testGetAllProjectsSuccess() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val project1 = ProjectEntity(
            projectId = UUID.randomUUID().toString(),
            projectName = "Project 1",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )
        val project2 = ProjectEntity(
            projectId = UUID.randomUUID().toString(),
            projectName = "Project 2",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )
        val project3 = ProjectEntity(
            projectId = UUID.randomUUID().toString(),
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
        val userId = "user-" + UUID.randomUUID().toString()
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
        val userId = "user-" + UUID.randomUUID().toString()
        val projectId = UUID.randomUUID().toString()
        val project = ProjectEntity(
            projectId = projectId,
            projectName = "Retrieve Test Project",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findById(projectId) } returns Optional.of(project)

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
        val nonExistentProjectId = "non-existent-project-" + UUID.randomUUID().toString()
        every { projectRepository.findById(nonExistentProjectId) } returns Optional.empty()

        // Act
        val result = projectService.getProject(nonExistentProjectId)

        // Assert
        result.isLeft() shouldBe true
        verify { projectRepository.findById(nonExistentProjectId) }
    }

    @Test
    @DisplayName("Should successfully update project name")
    fun testUpdateProjectSuccess() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val projectId = UUID.randomUUID().toString()
        val originalProject = ProjectEntity(
            projectId = projectId,
            projectName = "Original Name",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )
        val updatedProject = ProjectEntity(
            projectId = projectId,
            projectName = "Updated Name",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findById(projectId) } returns Optional.of(originalProject)
        every { projectRepository.save(any()) } returns updatedProject

        val updateRequest = UpdateProjectRequest(name = "Updated Name")

        // Act
        val result = projectService.updateProject(projectId, updateRequest, userId)

        // Assert
        result.isRight() shouldBe true
        result.getOrNull()?.name shouldBe "Updated Name"
        verify { projectRepository.findById(projectId) }
        verify { projectRepository.save(any()) }
    }

    @Test
    @DisplayName("Should return error when updating non-existent project")
    fun testUpdateProjectNotFoundError() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val nonExistentProjectId = "non-existent-project-" + UUID.randomUUID().toString()
        val updateRequest = UpdateProjectRequest(name = "New Name")

        every { projectRepository.findById(nonExistentProjectId) } returns Optional.empty()

        // Act
        val result = projectService.updateProject(nonExistentProjectId, updateRequest, userId)

        // Assert
        result.isLeft() shouldBe true
        verify { projectRepository.findById(nonExistentProjectId) }
    }

    @Test
    @DisplayName("Should return error when non-owner tries to update project")
    fun testUpdateProjectUnauthorizedError() {
        // Arrange
        val ownerId = "owner-" + UUID.randomUUID().toString()
        val hackerId = "hacker-" + UUID.randomUUID().toString()
        val projectId = UUID.randomUUID().toString()

        val project = ProjectEntity(
            projectId = projectId,
            projectName = "Owner Only Project",
            ownerId = ownerId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findById(projectId) } returns Optional.of(project)

        val updateRequest = UpdateProjectRequest(name = "Hacker Name")

        // Act
        val result = projectService.updateProject(projectId, updateRequest, hackerId)

        // Assert
        result.isLeft() shouldBe true
        verify { projectRepository.findById(projectId) }
    }

    @Test
    @DisplayName("Should successfully delete a project by owner")
    fun testDeleteProjectSuccess() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val projectId = UUID.randomUUID().toString()
        val project = ProjectEntity(
            projectId = projectId,
            projectName = "Delete Me",
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findById(projectId) } returns Optional.of(project)
        every { projectRepository.delete(any()) } returns Unit

        // Act
        val result = projectService.deleteProject(projectId, userId)

        // Assert
        result.isRight() shouldBe true
        verify { projectRepository.findById(projectId) }
        verify { projectRepository.delete(any()) }
    }

    @Test
    @DisplayName("Should return error when non-owner tries to delete project")
    fun testDeleteProjectUnauthorizedError() {
        // Arrange
        val ownerId = "owner-" + UUID.randomUUID().toString()
        val hackerId = "hacker-" + UUID.randomUUID().toString()
        val projectId = UUID.randomUUID().toString()

        val project = ProjectEntity(
            projectId = projectId,
            projectName = "Protected Project",
            ownerId = ownerId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findById(projectId) } returns Optional.of(project)

        // Act
        val result = projectService.deleteProject(projectId, hackerId)

        // Assert
        result.isLeft() shouldBe true
        verify { projectRepository.findById(projectId) }
    }

    @Test
    @DisplayName("Should return error when deleting non-existent project")
    fun testDeleteProjectNotFoundError() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val nonExistentProjectId = "non-existent-project-" + UUID.randomUUID().toString()

        every { projectRepository.findById(nonExistentProjectId) } returns Optional.empty()

        // Act
        val result = projectService.deleteProject(nonExistentProjectId, userId)

        // Assert
        result.isLeft() shouldBe true
        verify { projectRepository.findById(nonExistentProjectId) }
    }

    @Test
    @DisplayName("Should successfully create project with auto-generated ID")
    fun testCreateProjectGeneratesUniqueId() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val createRequest1 = CreateProjectRequest(name = faker.name.lastName())
        val createRequest2 = CreateProjectRequest(name = faker.name.lastName())

        setupSuccessfulProjectCreationMocks(createRequest1, userId, UUID.randomUUID().toString())
        setupSuccessfulProjectCreationMocks(createRequest2, userId, UUID.randomUUID().toString())

        // Act
        val result1 = projectService.createProject(createRequest1, userId)
        val result2 = projectService.createProject(createRequest2, userId)

        // Assert
        val projectId1 = result1.getOrNull()?.projectId!!
        val projectId2 = result2.getOrNull()?.projectId!!
        projectId1 shouldNotBe projectId2
    }

    @Test
    @DisplayName("Should set owner to requesting user on project creation")
    fun testCreateProjectSetsCorrectOwner() {
        // Arrange
        val userId = "specific-user-" + UUID.randomUUID().toString()
        val createRequest = CreateProjectRequest(name = faker.name.lastName())
        setupSuccessfulProjectCreationMocks(createRequest, userId)

        // Act
        val result = projectService.createProject(createRequest, userId)

        // Assert
        result.isRight() shouldBe true
        result.getOrNull()?.ownerId shouldBe userId
    }

    @Test
    @DisplayName("Should successfully update project to new name")
    fun testUpdateProjectChangesName() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val projectId = UUID.randomUUID().toString()
        val oldName = faker.name.firstName()
        val newName = faker.name.lastName()

        val originalProject = ProjectEntity(
            projectId = projectId,
            projectName = oldName,
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        val updatedProject = ProjectEntity(
            projectId = projectId,
            projectName = newName,
            ownerId = userId,
            recordingIds = emptyList(),
            users = listOf(ProjectEntity.ProjectUser(userId = userId, role = ProjectEntity.ProjectRole.OWNER))
        )

        every { projectRepository.findById(projectId) } returns Optional.of(originalProject)
        every { projectRepository.save(any()) } returns updatedProject

        val updateRequest = UpdateProjectRequest(name = newName)

        // Act
        val result = projectService.updateProject(projectId, updateRequest, userId)

        // Assert
        result.isRight() shouldBe true
        result.getOrNull()?.name shouldBe newName
    }

    @Test
    @DisplayName("Should handle special characters in project name")
    fun testCreateProjectWithSpecialCharacterName() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val specialName = "Project!@#$%^&*()"
        val createRequest = CreateProjectRequest(name = specialName)
        setupSuccessfulProjectCreationMocks(createRequest, userId)

        // Act
        val result = projectService.createProject(createRequest, userId)

        // Assert
        result.isRight() shouldBe true
        result.getOrNull()?.name shouldBe specialName
    }

    @Test
    @DisplayName("Should handle very long project names")
    fun testCreateProjectWithLongName() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val longName = "A".repeat(100) + " Project"
        val createRequest = CreateProjectRequest(name = longName)
        setupSuccessfulProjectCreationMocks(createRequest, userId)

        // Act
        val result = projectService.createProject(createRequest, userId)

        // Assert
        result.isRight() shouldBe true
        result.getOrNull()?.name shouldBe longName
    }

    @Test
    @DisplayName("Should initialize project with owner in users list")
    fun testCreateProjectInitializesOwnerInUsersList() {
        // Arrange
        val userId = "user-" + UUID.randomUUID().toString()
        val createRequest = CreateProjectRequest(name = faker.name.firstName())
        setupSuccessfulProjectCreationMocks(createRequest, userId)

        // Act
        val result = projectService.createProject(createRequest, userId)

        // Assert
        result.isRight() shouldBe true
        val project = result.getOrNull()
        project?.users?.size shouldBe 1
        project?.users?.get(0)?.userId shouldBe userId
    }
}

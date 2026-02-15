package com.openearable.api.project.application.service

import com.openearable.api.auth.model.http.SignUpRequest
import com.openearable.api.auth.application.service.AuthenticationService
import com.openearable.api.common.TestConstants
import com.openearable.api.project.model.http.CreateProjectRequest
import com.openearable.api.project.model.http.UpdateProjectRequest
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import mu.KotlinLogging
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles

private val logger = KotlinLogging.logger {}

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("ProjectService CRUD Tests")
class ProjectServiceTest {

    @Autowired
    private lateinit var projectService: ProjectService

    @Autowired
    private lateinit var authenticationService: AuthenticationService

    private val testEmail = "projecttest@example.com"
    private val testPassword = "SecurePassword123!"
    private val testName = "Project Test User"

    @BeforeEach
    fun setUp() {
        logger.info { "Setting up ProjectServiceTest" }
        // Register a test user
        val signUpRequest = SignUpRequest(
            emailAddress = testEmail,
            password = testPassword,
            name = testName
        )
        authenticationService.register(signUpRequest)
    }

    @Test
    @DisplayName("Should successfully create a new project")
    fun testCreateProjectSuccess() {
        // Arrange
        val createRequest = CreateProjectRequest(name = "New Test Project")
        val testUserId = TestConstants.TEST_USER_ID

        // Act
        val result = projectService.createProject(createRequest, testUserId)

        // Assert
        result.isRight() shouldBe true
        val projectDto = result.getOrNull()
        projectDto shouldNotBe null
        projectDto?.name shouldBe "New Test Project"
        projectDto?.ownerId shouldBe testUserId
        projectDto?.projectId?.isNotBlank() shouldBe true
    }

    @Test
    @DisplayName("Should return error when creating project with duplicate name for same user")
    fun testCreateProjectDuplicateNameError() {
        // Arrange
        val projectName = "Duplicate Project"
        val createRequest1 = CreateProjectRequest(name = projectName)
        val createRequest2 = CreateProjectRequest(name = projectName)
        val testUserId = TestConstants.TEST_USER_ID

        // Act
        projectService.createProject(createRequest1, testUserId)
        val result = projectService.createProject(createRequest2, testUserId)

        // Assert
        result.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should allow same project name for different users")
    fun testCreateProjectSameNameDifferentUsers() {
        // Arrange
        val projectName = "Shared Project Name"
        val createRequest = CreateProjectRequest(name = projectName)
        val userId1 = TestConstants.TEST_USER_ID
        val userId2 = "different-user-456"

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
        val testUserId = TestConstants.TEST_USER_ID

        // Act
        val result = projectService.createProject(createRequest, testUserId)

        // Assert
        result.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should successfully retrieve all projects for a user")
    fun testGetAllProjectsSuccess() {
        // Arrange
        val testUserId = TestConstants.TEST_USER_ID
        val createRequest1 = CreateProjectRequest(name = "Project 1")
        val createRequest2 = CreateProjectRequest(name = "Project 2")
        val createRequest3 = CreateProjectRequest(name = "Project 3")

        projectService.createProject(createRequest1, testUserId)
        projectService.createProject(createRequest2, testUserId)
        projectService.createProject(createRequest3, testUserId)

        // Act
        val result = projectService.getAllProjects(testUserId)

        // Assert
        result.isRight() shouldBe true
        val projects = result.getOrNull()
        projects shouldNotBe null
        projects?.size?.let { it >= 3 } shouldBe true
    }

    @Test
    @DisplayName("Should return empty list when user has no projects")
    fun testGetAllProjectsEmptyList() {
        // Arrange
        val testUserId = "user-with-no-projects-" + System.nanoTime()

        // Act
        val result = projectService.getAllProjects(testUserId)

        // Assert
        result.isRight() shouldBe true
        val projects = result.getOrNull()
        projects?.size shouldBe 0
    }

    @Test
    @DisplayName("Should successfully retrieve a specific project by ID")
    fun testGetProjectByIdSuccess() {
        // Arrange
        val testUserId = TestConstants.TEST_USER_ID
        val createRequest = CreateProjectRequest(name = "Retrieve Test Project")
        val createResult = projectService.createProject(createRequest, testUserId)
        val projectId = createResult.getOrNull()?.projectId!!

        // Act
        val result = projectService.getProject(projectId)

        // Assert
        result.isRight() shouldBe true
        val project = result.getOrNull()
        project shouldNotBe null
        project?.projectId shouldBe projectId
        project?.name shouldBe "Retrieve Test Project"
    }

    @Test
    @DisplayName("Should return error when retrieving non-existent project")
    fun testGetProjectNotFoundError() {
        // Arrange
        val nonExistentProjectId = "non-existent-project-" + System.nanoTime()

        // Act
        val result = projectService.getProject(nonExistentProjectId)

        // Assert
        result.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should successfully update project name")
    fun testUpdateProjectSuccess() {
        // Arrange
        val testUserId = TestConstants.TEST_USER_ID
        val createRequest = CreateProjectRequest(name = "Original Name")
        val createResult = projectService.createProject(createRequest, testUserId)
        val projectId = createResult.getOrNull()?.projectId!!

        val updateRequest = UpdateProjectRequest(name = "Updated Name")

        // Act
        val result = projectService.updateProject(projectId, updateRequest, testUserId)

        // Assert
        result.isRight() shouldBe true
        val updatedProject = projectService.getProject(projectId)
        updatedProject.getOrNull()?.name shouldBe "Updated Name"
    }

    @Test
    @DisplayName("Should return error when updating non-existent project")
    fun testUpdateProjectNotFoundError() {
        // Arrange
        val testUserId = TestConstants.TEST_USER_ID
        val nonExistentProjectId = "non-existent-project-" + System.nanoTime()
        val updateRequest = UpdateProjectRequest(name = "New Name")

        // Act
        val result = projectService.updateProject(nonExistentProjectId, updateRequest, testUserId)

        // Assert
        result.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should return error when non-owner tries to update project")
    fun testUpdateProjectUnauthorizedError() {
        // Arrange
        val ownerId = TestConstants.TEST_USER_ID
        val createRequest = CreateProjectRequest(name = "Owner Only Project")
        val createResult = projectService.createProject(createRequest, ownerId)
        val projectId = createResult.getOrNull()?.projectId!!

        val updateRequest = UpdateProjectRequest(name = "Hacker Name")
        val hackerId = "hacker-user-" + System.nanoTime()

        // Act
        val result = projectService.updateProject(projectId, updateRequest, hackerId)

        // Assert
        result.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should successfully delete a project by owner")
    fun testDeleteProjectSuccess() {
        // Arrange
        val testUserId = TestConstants.TEST_USER_ID
        val createRequest = CreateProjectRequest(name = "Delete Me")
        val createResult = projectService.createProject(createRequest, testUserId)
        val projectId = createResult.getOrNull()?.projectId!!

        // Act
        val result = projectService.deleteProject(projectId, testUserId)

        // Assert
        result.isRight() shouldBe true

        // Verify project is deleted
        val getResult = projectService.getProject(projectId)
        getResult.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should return error when non-owner tries to delete project")
    fun testDeleteProjectUnauthorizedError() {
        // Arrange
        val ownerId = TestConstants.TEST_USER_ID
        val createRequest = CreateProjectRequest(name = "Protected Project")
        val createResult = projectService.createProject(createRequest, ownerId)
        val projectId = createResult.getOrNull()?.projectId!!

        val hackerId = "hacker-user-" + System.nanoTime()

        // Act
        val result = projectService.deleteProject(projectId, hackerId)

        // Assert
        result.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should return error when deleting non-existent project")
    fun testDeleteProjectNotFoundError() {
        // Arrange
        val testUserId = TestConstants.TEST_USER_ID
        val nonExistentProjectId = "non-existent-project-" + System.nanoTime()

        // Act
        val result = projectService.deleteProject(nonExistentProjectId, testUserId)

        // Assert
        result.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should successfully create project with auto-generated ID")
    fun testCreateProjectGeneratesUniqueId() {
        // Arrange
        val testUserId = TestConstants.TEST_USER_ID
        val createRequest1 = CreateProjectRequest(name = "Project Alpha")
        val createRequest2 = CreateProjectRequest(name = "Project Beta")

        // Act
        val result1 = projectService.createProject(createRequest1, testUserId)
        val result2 = projectService.createProject(createRequest2, testUserId)

        // Assert
        val projectId1 = result1.getOrNull()?.projectId!!
        val projectId2 = result2.getOrNull()?.projectId!!
        projectId1 shouldNotBe projectId2
    }

    @Test
    @DisplayName("Should set owner to requesting user on project creation")
    fun testCreateProjectSetsCorrectOwner() {
        // Arrange
        val testUserId = "specific-user-" + System.nanoTime()
        val createRequest = CreateProjectRequest(name = "Owner Test")

        // Act
        val result = projectService.createProject(createRequest, testUserId)

        // Assert
        result.isRight() shouldBe true
        result.getOrNull()?.ownerId shouldBe testUserId
    }

    @Test
    @DisplayName("Should successfully update project to new name")
    fun testUpdateProjectChangesName() {
        // Arrange
        val testUserId = TestConstants.TEST_USER_ID
        val createRequest = CreateProjectRequest(name = "Old Name")
        val createResult = projectService.createProject(createRequest, testUserId)
        val projectId = createResult.getOrNull()?.projectId!!

        val newName = "Completely New Name"
        val updateRequest = UpdateProjectRequest(name = newName)

        // Act
        projectService.updateProject(projectId, updateRequest, testUserId)

        // Assert
        val retrievedProject = projectService.getProject(projectId).getOrNull()
        retrievedProject?.name shouldBe newName
    }

    @Test
    @DisplayName("Should handle special characters in project name")
    fun testCreateProjectWithSpecialCharacterName() {
        // Arrange
        val testUserId = TestConstants.TEST_USER_ID
        val specialName = "Project!@#$%^&*()"
        val createRequest = CreateProjectRequest(name = specialName)

        // Act
        val result = projectService.createProject(createRequest, testUserId)

        // Assert
        result.isRight() shouldBe true
        result.getOrNull()?.name shouldBe specialName
    }

    @Test
    @DisplayName("Should handle very long project names")
    fun testCreateProjectWithLongName() {
        // Arrange
        val testUserId = TestConstants.TEST_USER_ID
        val longName = "A".repeat(100) + " Project"
        val createRequest = CreateProjectRequest(name = longName)

        // Act
        val result = projectService.createProject(createRequest, testUserId)

        // Assert
        result.isRight() shouldBe true
        result.getOrNull()?.name shouldBe longName
    }

    @Test
    @DisplayName("Should initialize project with owner in users list")
    fun testCreateProjectInitializesOwnerInUsersList() {
        // Arrange
        val testUserId = TestConstants.TEST_USER_ID
        val createRequest = CreateProjectRequest(name = "Owner Check Project")

        // Act
        val result = projectService.createProject(createRequest, testUserId)

        // Assert
        result.isRight() shouldBe true
        val project = result.getOrNull()
        project?.users?.size shouldBe 1
        project?.users?.get(0)?.userId shouldBe testUserId
    }
}

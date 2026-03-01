package com.openearable.api.project.application.service

import com.openearable.api.common.BaseServiceTest
import com.openearable.api.common.TestDataFactory
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.project.model.http.AddProjectUserRequest
import com.openearable.api.project.model.http.UpdateProjectUserRequest
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.user.interfaces.out.UserRepository
import com.openearable.api.user.model.entity.UserEntity
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import java.util.Optional
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

@DisplayName("ProjectService - User Management Tests")
class ProjectServiceUserManagementTest : BaseServiceTest() {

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

    private fun setupProjectFound(project: ProjectEntity) {
        every { projectRepository.findById(project.projectId) } returns Optional.of(project)
    }

    private fun setupProjectNotFound(projectId: String) {
        every { projectRepository.findById(projectId) } returns Optional.empty()
    }

    private fun setupUserFoundByEmail(email: String, user: UserEntity) {
        every { userRepository.findByEmailAddress(email) } returns Optional.of(user)
    }

    private fun setupUserNotFoundByEmail(email: String) {
        every { userRepository.findByEmailAddress(email) } returns Optional.empty()
    }

    private fun setupSaveReturnsInput() {
        every { projectRepository.save(any()) } answers { firstArg<ProjectEntity>() }
    }

    /**
     * The addUser and updateUserRole methods call mapProjectUsersToProjectUserDtos,
     * which resolves each ProjectUser via userRepository.findById and storageClient.generateGetUrl.
     * This helper stubs those calls for a list of UserEntity objects.
     */
    private fun setupUserResolution(vararg users: UserEntity) {
        users.forEach { user ->
            every { userRepository.findById(user.userId) } returns Optional.of(user)
            if (user.pictureKey != null) {
                every { storageClient.generateGetUrl(user.pictureKey!!) } returns "https://s3.example.com/${user.pictureKey}"
            }
        }
    }

    // ==================== AddUser Tests ====================

    @Nested
    @DisplayName("AddUser")
    inner class AddUserTests {

        @Test
        @DisplayName("1 - Should add user to project successfully")
        fun testAddUserSuccess() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(ownerId = ownerId)
            val userToAdd = TestDataFactory.createUser(emailAddress = "newuser@example.com")
            val request = AddProjectUserRequest(
                emailAddress = "newuser@example.com",
                role = ProjectEntity.ProjectRole.EDITOR,
            )

            setupProjectFound(project)
            setupUserFoundByEmail("newuser@example.com", userToAdd)
            setupSaveReturnsInput()
            // Stub user resolution for mapProjectUsersToProjectUserDtos (owner + new user)
            setupUserResolution(
                TestDataFactory.createUser(userId = ownerId, emailAddress = "owner@example.com"),
                userToAdd,
            )

            // Act
            val result = projectService.addUser(project.projectId, request, ownerId)

            // Assert
            result.isRight() shouldBe true
            val users = result.getOrNull()!!
            users.any { it.userId == userToAdd.userId } shouldBe true
            verify(exactly = 1) { projectRepository.findById(project.projectId) }
            verify(exactly = 1) { userRepository.findByEmailAddress("newuser@example.com") }
            verify(exactly = 1) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("2 - Should return NotFoundError when user email does not exist")
        fun testAddUserEmailNotFound() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(ownerId = ownerId)
            val request = AddProjectUserRequest(
                emailAddress = "nonexistent@example.com",
                role = ProjectEntity.ProjectRole.VIEWER,
            )

            setupProjectFound(project)
            // The code lowercases and trims the email before lookup
            setupUserNotFoundByEmail("nonexistent@example.com")

            // Act
            val result = projectService.addUser(project.projectId, request, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()
            result.leftOrNull()!!.message shouldContain "nonexistent@example.com"
            verify(exactly = 1) { projectRepository.findById(project.projectId) }
            verify(exactly = 1) { userRepository.findByEmailAddress("nonexistent@example.com") }
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("3 - Should return ConflictError when user is already a member")
        fun testAddDuplicateUser() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val existingMember = TestDataFactory.createUser(emailAddress = "member@example.com")
            val project = TestDataFactory.createProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = existingMember.userId, role = ProjectEntity.ProjectRole.EDITOR),
                ),
            )
            val request = AddProjectUserRequest(
                emailAddress = "member@example.com",
                role = ProjectEntity.ProjectRole.EDITOR,
            )

            setupProjectFound(project)
            setupUserFoundByEmail("member@example.com", existingMember)

            // Act
            val result = projectService.addUser(project.projectId, request, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.ConflictError>()
            result.leftOrNull()!!.message shouldContain "already"
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("4 - Should return NotAllowedError when non-owner tries to add user")
        fun testNonOwnerCannotAddUser() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val nonOwnerId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(ownerId = ownerId)
            val request = AddProjectUserRequest(
                emailAddress = "someone@example.com",
                role = ProjectEntity.ProjectRole.VIEWER,
            )

            setupProjectFound(project)

            // Act
            val result = projectService.addUser(project.projectId, request, nonOwnerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()
            result.leftOrNull()!!.message shouldContain "Only project owners"
            verify(exactly = 1) { projectRepository.findById(project.projectId) }
            verify(exactly = 0) { userRepository.findByEmailAddress(any()) }
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("5a - Should add user with VIEWER role")
        fun testAddUserWithViewerRole() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(ownerId = ownerId)
            val viewer = TestDataFactory.createUser(emailAddress = "viewer@example.com")
            val request = AddProjectUserRequest(
                emailAddress = "viewer@example.com",
                role = ProjectEntity.ProjectRole.VIEWER,
            )

            setupProjectFound(project)
            setupUserFoundByEmail("viewer@example.com", viewer)
            setupSaveReturnsInput()
            setupUserResolution(
                TestDataFactory.createUser(userId = ownerId, emailAddress = "owner@example.com"),
                viewer,
            )

            // Act
            val result = projectService.addUser(project.projectId, request, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 1) { projectRepository.save(match { entity ->
                entity.users.any { it.userId == viewer.userId && it.role == ProjectEntity.ProjectRole.VIEWER }
            }) }
        }

        @Test
        @DisplayName("5b - Should add user with EDITOR role")
        fun testAddUserWithEditorRole() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(ownerId = ownerId)
            val editor = TestDataFactory.createUser(emailAddress = "editor@example.com")
            val request = AddProjectUserRequest(
                emailAddress = "editor@example.com",
                role = ProjectEntity.ProjectRole.EDITOR,
            )

            setupProjectFound(project)
            setupUserFoundByEmail("editor@example.com", editor)
            setupSaveReturnsInput()
            setupUserResolution(
                TestDataFactory.createUser(userId = ownerId, emailAddress = "owner@example.com"),
                editor,
            )

            // Act
            val result = projectService.addUser(project.projectId, request, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 1) { projectRepository.save(match { entity ->
                entity.users.any { it.userId == editor.userId && it.role == ProjectEntity.ProjectRole.EDITOR }
            }) }
        }

        @Test
        @DisplayName("6 - Should perform case-insensitive email lookup (lowercased before query)")
        fun testAddUserCaseInsensitiveEmail() {
            // The implementation calls: request.emailAddress.lowercase().trim()
            // So "USER@EXAMPLE.COM" becomes "user@example.com" for the repository lookup.
            val ownerId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(ownerId = ownerId)
            val user = TestDataFactory.createUser(emailAddress = "user@example.com")
            val request = AddProjectUserRequest(
                emailAddress = "USER@EXAMPLE.COM",
                role = ProjectEntity.ProjectRole.EDITOR,
            )

            setupProjectFound(project)
            setupUserFoundByEmail("user@example.com", user)
            setupSaveReturnsInput()
            setupUserResolution(
                TestDataFactory.createUser(userId = ownerId, emailAddress = "owner@example.com"),
                user,
            )

            // Act
            val result = projectService.addUser(project.projectId, request, ownerId)

            // Assert
            result.isRight() shouldBe true
            // Verify the repository was queried with the lowercased email
            verify(exactly = 1) { userRepository.findByEmailAddress("user@example.com") }
        }

        @Test
        @DisplayName("7 - Should trim whitespace from email before lookup")
        fun testAddUserTrimsWhitespace() {
            // The implementation calls: request.emailAddress.lowercase().trim()
            // So "  user@example.com  " becomes "user@example.com"
            val ownerId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(ownerId = ownerId)
            val user = TestDataFactory.createUser(emailAddress = "user@example.com")
            val request = AddProjectUserRequest(
                emailAddress = "  user@example.com  ",
                role = ProjectEntity.ProjectRole.VIEWER,
            )

            setupProjectFound(project)
            setupUserFoundByEmail("user@example.com", user)
            setupSaveReturnsInput()
            setupUserResolution(
                TestDataFactory.createUser(userId = ownerId, emailAddress = "owner@example.com"),
                user,
            )

            // Act
            val result = projectService.addUser(project.projectId, request, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 1) { userRepository.findByEmailAddress("user@example.com") }
        }

        @Test
        @DisplayName("Should return NotFoundError when project does not exist")
        fun testAddUserProjectNotFound() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val request = AddProjectUserRequest(
                emailAddress = "someone@example.com",
                role = ProjectEntity.ProjectRole.VIEWER,
            )

            setupProjectNotFound(projectId)

            // Act
            val result = projectService.addUser(projectId, request, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()
            result.leftOrNull()!!.message shouldContain projectId
            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 0) { userRepository.findByEmailAddress(any()) }
            verify(exactly = 0) { projectRepository.save(any()) }
        }
    }

    // ==================== UpdateUserRole Tests ====================

    @Nested
    @DisplayName("UpdateUserRole")
    inner class UpdateUserRoleTests {

        @Test
        @DisplayName("8 - Should update user role successfully")
        fun testUpdateUserRoleSuccess() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val memberId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = memberId, role = ProjectEntity.ProjectRole.VIEWER),
                ),
            )
            val request = UpdateProjectUserRequest(
                userId = memberId,
                role = ProjectEntity.ProjectRole.EDITOR,
            )

            setupProjectFound(project)
            setupSaveReturnsInput()
            setupUserResolution(
                TestDataFactory.createUser(userId = ownerId, emailAddress = "owner@example.com"),
                TestDataFactory.createUser(userId = memberId, emailAddress = "member@example.com"),
            )

            // Act
            val result = projectService.updateUserRole(project.projectId, request, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 1) { projectRepository.save(match { entity ->
                entity.users.find { it.userId == memberId }?.role == ProjectEntity.ProjectRole.EDITOR
            }) }
        }

        @Test
        @DisplayName("9 - Should return BadRequestError when trying to assign OWNER role")
        fun testCannotAssignOwnerRole() {
            // The implementation explicitly prevents assigning OWNER role
            val ownerId = IdGenerator.generateId("usr")
            val memberId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = memberId, role = ProjectEntity.ProjectRole.VIEWER),
                ),
            )
            val request = UpdateProjectUserRequest(
                userId = memberId,
                role = ProjectEntity.ProjectRole.OWNER,
            )

            setupProjectFound(project)

            // Act
            val result = projectService.updateUserRole(project.projectId, request, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.BadRequestError>()
            result.leftOrNull()!!.message shouldContain "Cannot assign OWNER role"
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("10 - Should return BadRequestError when non-owner tries to update roles")
        fun testNonOwnerCannotUpdateRoles() {
            // The implementation returns BadRequestError (not NotAllowedError) for this case
            val ownerId = IdGenerator.generateId("usr")
            val nonOwnerId = IdGenerator.generateId("usr")
            val memberId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = memberId, role = ProjectEntity.ProjectRole.VIEWER),
                    ProjectEntity.ProjectUser(userId = nonOwnerId, role = ProjectEntity.ProjectRole.EDITOR),
                ),
            )
            val request = UpdateProjectUserRequest(
                userId = memberId,
                role = ProjectEntity.ProjectRole.EDITOR,
            )

            setupProjectFound(project)

            // Act
            val result = projectService.updateUserRole(project.projectId, request, nonOwnerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.BadRequestError>()
            result.leftOrNull()!!.message shouldContain "permission"
            verify(exactly = 1) { projectRepository.findById(project.projectId) }
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("11 - Should return NotFoundError when user is not in the project")
        fun testUpdateRoleUserNotInProject() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val unknownUserId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(ownerId = ownerId)
            val request = UpdateProjectUserRequest(
                userId = unknownUserId,
                role = ProjectEntity.ProjectRole.EDITOR,
            )

            setupProjectFound(project)

            // Act
            val result = projectService.updateUserRole(project.projectId, request, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()
            result.leftOrNull()!!.message shouldContain unknownUserId
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("12 - Should return NotFoundError when project does not exist")
        fun testUpdateRoleProjectNotFound() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")
            val request = UpdateProjectUserRequest(
                userId = IdGenerator.generateId("usr"),
                role = ProjectEntity.ProjectRole.EDITOR,
            )

            setupProjectNotFound(projectId)

            // Act
            val result = projectService.updateUserRole(projectId, request, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()
            result.leftOrNull()!!.message shouldContain projectId
            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("13 - Should return BadRequestError when trying to update the OWNER user's role to OWNER")
        fun testUpdateOwnerRoleFails() {
            // The implementation checks request.role == OWNER before looking up the user.
            // So even if the target is the owner user, the OWNER role check triggers first.
            val ownerId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(ownerId = ownerId)
            val request = UpdateProjectUserRequest(
                userId = ownerId,
                role = ProjectEntity.ProjectRole.OWNER,
            )

            setupProjectFound(project)

            // Act
            val result = projectService.updateUserRole(project.projectId, request, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.BadRequestError>()
            result.leftOrNull()!!.message shouldContain "Cannot assign OWNER role"
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("14 - Should change VIEWER to EDITOR successfully")
        fun testChangeViewerToEditor() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val viewerId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = viewerId, role = ProjectEntity.ProjectRole.VIEWER),
                ),
            )
            val request = UpdateProjectUserRequest(
                userId = viewerId,
                role = ProjectEntity.ProjectRole.EDITOR,
            )

            setupProjectFound(project)
            setupSaveReturnsInput()
            setupUserResolution(
                TestDataFactory.createUser(userId = ownerId, emailAddress = "owner@example.com"),
                TestDataFactory.createUser(userId = viewerId, emailAddress = "viewer@example.com"),
            )

            // Act
            val result = projectService.updateUserRole(project.projectId, request, ownerId)

            // Assert
            result.isRight() shouldBe true
            val dtos = result.getOrNull()!!
            dtos.find { it.userId == viewerId }?.role shouldBe ProjectEntity.ProjectRole.EDITOR
            verify(exactly = 1) { projectRepository.save(match { entity ->
                entity.users.find { it.userId == viewerId }?.role == ProjectEntity.ProjectRole.EDITOR
            }) }
        }
    }

    // ==================== RemoveUser Tests ====================

    @Nested
    @DisplayName("RemoveUser")
    inner class RemoveUserTests {

        @Test
        @DisplayName("15 - Should remove user from project successfully")
        fun testRemoveUserSuccess() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val memberId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = memberId, role = ProjectEntity.ProjectRole.EDITOR),
                ),
            )

            setupProjectFound(project)
            setupSaveReturnsInput()

            // Act
            val result = projectService.removeUser(project.projectId, memberId, ownerId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 1) { projectRepository.findById(project.projectId) }
            verify(exactly = 1) { projectRepository.save(match { entity ->
                entity.users.none { it.userId == memberId }
            }) }
        }

        @Test
        @DisplayName("16 - Should return NotAllowedError when non-owner tries to remove user")
        fun testNonOwnerCannotRemoveUser() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val nonOwnerId = IdGenerator.generateId("usr")
            val memberId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = nonOwnerId, role = ProjectEntity.ProjectRole.EDITOR),
                    ProjectEntity.ProjectUser(userId = memberId, role = ProjectEntity.ProjectRole.VIEWER),
                ),
            )

            setupProjectFound(project)

            // Act
            val result = projectService.removeUser(project.projectId, memberId, nonOwnerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()
            result.leftOrNull()!!.message shouldContain "Only project owners"
            verify(exactly = 1) { projectRepository.findById(project.projectId) }
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("17 - Should return NotFoundError when user is not in the project")
        fun testRemoveUserNotInProject() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val unknownUserId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(ownerId = ownerId)

            setupProjectFound(project)

            // Act
            val result = projectService.removeUser(project.projectId, unknownUserId, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()
            result.leftOrNull()!!.message shouldContain unknownUserId
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("18 - Should return NotFoundError when project does not exist")
        fun testRemoveUserProjectNotFound() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")

            setupProjectNotFound(projectId)

            // Act
            val result = projectService.removeUser(projectId, IdGenerator.generateId("usr"), ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()
            result.leftOrNull()!!.message shouldContain projectId
            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("19 - No explicit business rule prevents removing the owner entry from the users list")
        fun testRemoveOwnerNotExplicitlyPrevented() {
            // NOTE: The removeUser implementation does NOT explicitly check whether the objectId
            // belongs to the owner. It only checks that the *requesting* user is the owner.
            // So the owner can technically remove themselves from the users list.
            // This is likely a bug or missing business rule, but the test reflects actual behavior.
            val ownerId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                ),
            )

            setupProjectFound(project)
            setupSaveReturnsInput()

            // Act - owner removes themselves from users list
            val result = projectService.removeUser(project.projectId, ownerId, ownerId)

            // Assert - the implementation allows this (no explicit owner protection)
            result.isRight() shouldBe true
            verify(exactly = 1) { projectRepository.save(match { entity ->
                entity.users.none { it.userId == ownerId }
            }) }
        }
    }

    // ==================== LeaveProject Tests ====================

    @Nested
    @DisplayName("LeaveProject")
    inner class LeaveProjectTests {

        @Test
        @DisplayName("20 - Should allow non-owner to leave the project")
        fun testLeaveProjectSuccess() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val memberId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                    ProjectEntity.ProjectUser(userId = memberId, role = ProjectEntity.ProjectRole.EDITOR),
                ),
            )

            setupProjectFound(project)
            setupSaveReturnsInput()

            // Act
            val result = projectService.leaveProject(project.projectId, memberId)

            // Assert
            result.isRight() shouldBe true
            verify(exactly = 1) { projectRepository.findById(project.projectId) }
            verify(exactly = 1) { projectRepository.save(match { entity ->
                entity.users.none { it.userId == memberId }
            }) }
        }

        @Test
        @DisplayName("21 - Should return BadRequestError when owner tries to leave")
        fun testOwnerCannotLeaveProject() {
            // The implementation checks project.ownerId == userId and returns BadRequestError
            val ownerId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(ownerId = ownerId)

            setupProjectFound(project)

            // Act
            val result = projectService.leaveProject(project.projectId, ownerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.BadRequestError>()
            result.leftOrNull()!!.message shouldContain "owner cannot leave"
            verify(exactly = 1) { projectRepository.findById(project.projectId) }
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("22 - Should return NotFoundError when user is not a member of the project")
        fun testLeaveProjectUserNotMember() {
            // Arrange
            val ownerId = IdGenerator.generateId("usr")
            val nonMemberId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(ownerId = ownerId)

            setupProjectFound(project)

            // Act
            val result = projectService.leaveProject(project.projectId, nonMemberId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()
            result.leftOrNull()!!.message shouldContain nonMemberId
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("23 - Should return NotFoundError when project does not exist")
        fun testLeaveProjectNotFound() {
            // Arrange
            val userId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")

            setupProjectNotFound(projectId)

            // Act
            val result = projectService.leaveProject(projectId, userId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()
            result.leftOrNull()!!.message shouldContain projectId
            verify(exactly = 1) { projectRepository.findById(projectId) }
            verify(exactly = 0) { projectRepository.save(any()) }
        }

        @Test
        @DisplayName("24 - Should return NotFoundError when user tries to leave but is not a member")
        fun testLeaveProjectNotAMember() {
            // This is the same scenario as #22 — the implementation finds the user in the
            // project.users list; if not found, it returns NotFoundError for the userId.
            val ownerId = IdGenerator.generateId("usr")
            val strangerId = IdGenerator.generateId("usr")
            val project = TestDataFactory.createProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER),
                ),
            )

            setupProjectFound(project)

            // Act
            val result = projectService.leaveProject(project.projectId, strangerId)

            // Assert
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()
            result.leftOrNull()!!.message shouldContain strangerId
            verify(exactly = 1) { projectRepository.findById(project.projectId) }
            verify(exactly = 0) { projectRepository.save(any()) }
        }
    }
}


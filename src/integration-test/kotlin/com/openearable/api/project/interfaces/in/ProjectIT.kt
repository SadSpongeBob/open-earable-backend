package com.openearable.api.project.interfaces.`in`

import com.ninjasquad.springmockk.MockkBean
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.factories.AuthFactory
import com.openearable.api.factories.IntegrationUserFactory
import com.openearable.api.factories.ProjectFactory
import com.openearable.api.factories.RecordingFactory
import com.openearable.api.infrastructure.RestTestClient
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.storage.model.dto.FileMetadata
import com.openearable.api.storage.model.dto.PresignedPut
import com.openearable.api.user.interfaces.out.UserRepository
import com.openearable.api.user.model.entity.UserEntity
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.every
import io.mockk.verify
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
@DisplayName("Project Module Integration Tester")
class ProjectIT : RestTestClient() {
    @Autowired private lateinit var projectRepository: ProjectRepository
    @Autowired private lateinit var userRepository: UserRepository
    @Autowired private lateinit var userFactory: IntegrationUserFactory
    @Autowired private lateinit var recordingRepository: RecordingRepository

    @MockkBean @Autowired private lateinit var storageClient: StorageClient

    private fun createAndSaveUser(
        userId: String = IdGenerator.generateId("usr"),
        emailAddress: String = AuthFactory.generateEmail(),
        password: String = "StrongPassword123!",
        pictureKey: String? = null,
    ): UserEntity {
        val user = userFactory.createUserEntity(
            userId = userId,
            emailAddress = emailAddress,
            password = password,
            pictureKey = pictureKey,
        )
        return userRepository.save(user.copy(pictureKey = pictureKey))
    }

    private fun createAndSaveProject(
        projectId: String = IdGenerator.generateId("prj"),
        ownerId: String,
        projectName: String = faker.gameOfThrones.houses(),
        users: List<ProjectEntity.ProjectUser> = emptyList(),
        recordingIds: List<String> = emptyList(),
    ): ProjectEntity {
        val project = ProjectEntity(
            projectId = projectId,
            projectName = projectName,
            ownerId = ownerId,
            users = listOf(
                ProjectEntity.ProjectUser(userId = ownerId, role = ProjectEntity.ProjectRole.OWNER)
            ).plus(users),
            recordingIds = recordingIds,
        )
        return projectRepository.save(project)
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(1)
    @DisplayName("Repository Test")
    inner class RepositoryTest {
        @Test
        @Order(1)
        @DisplayName("Project Save + Load Trip Test")
        fun `project save + load test`() {
            val ownerId = IdGenerator.generateId("usr")
            val projectId = IdGenerator.generateId("prj")

            val projectEntity = ProjectFactory.createProjectEntity(
                projectId = projectId,
                ownerId = ownerId,
                recordingIds = emptyList(),
                users = emptyList(),
            )
            projectRepository.save(projectEntity)

            val loaded = projectRepository.findById(projectId)

            loaded.isPresent shouldBe true
            loaded.get().projectId shouldBe projectId
            loaded.get().ownerId shouldBe ownerId
        }

        @Test
        @Order(2)
        @DisplayName("Project Find All By Owner Test")
        fun `should find all projects by owner id test`() {
            val ownerId = IdGenerator.generateId("usr")

            val first = ProjectFactory.createProjectEntity(ownerId = ownerId, recordingIds = emptyList(), users = emptyList())
            val second = ProjectFactory.createProjectEntity(ownerId = ownerId, recordingIds = emptyList(), users = emptyList())
            projectRepository.save(first)
            projectRepository.save(second)

            val loaded = projectRepository.findAllByOwnerId(ownerId)

            loaded shouldHaveSize 2
        }

        @Test
        @Order(3)
        @DisplayName("Project Find All By User Test")
        fun `should find all projects by user id test`() {
            val ownerId = IdGenerator.generateId("usr")
            val memberId = IdGenerator.generateId("usr")

            val project = ProjectFactory.createProjectEntity(
                ownerId = ownerId,
                recordingIds = emptyList(),
                users = listOf(ProjectFactory.createProjectUser(userId = memberId)),
            )
            projectRepository.save(project)

            val loaded = projectRepository.findAllByUserId(memberId)

            loaded shouldHaveSize 1
            loaded.first().projectId shouldBe project.projectId
        }

        @Test
        @Order(4)
        @DisplayName("Project Delete Test")
        fun `should delete project test`() {
            val ownerId = IdGenerator.generateId("usr")
            val projectEntity = ProjectFactory.createProjectEntity(
                ownerId = ownerId,
                recordingIds = emptyList(),
                users = emptyList(),
            )
            projectRepository.save(projectEntity)

            projectRepository.deleteById(projectEntity.projectId)

            projectRepository.findById(projectEntity.projectId).isPresent shouldBe false
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(2)
    @DisplayName("Controller Test")
    inner class ControllerTest {
        @BeforeEach
        fun mockStorage() {
            every { storageClient.generateGetUrl(any(), any()) } returns faker.internet.domain()
            every { storageClient.generatePutUrl(any(), any()) } answers {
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
            every { storageClient.getFileMetadata(any()) } returns FileMetadata(
                contentType = "video/mp4",
                sizeBytes = 1024L,
            )
        }

        @Test
        @Order(1)
        @DisplayName("Create Project Successful Test")
        fun `should return 201 when create project`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId)

            val projectName = faker.gameOfThrones.houses()
            val request = mapOf("name" to projectName)
            val response = post<String>("/project", request, userId = userId)

            response.statusCode shouldBe HttpStatus.CREATED
            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("projectName") shouldBe projectName
                data.getString("ownerId") shouldBe userId
            }
        }

        @Test
        @Order(2)
        @DisplayName("Create Project Blank Name Error Test")
        fun `should return 400 when create project with blank name`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId)

            val request = mapOf("name" to "")
            val response = post<String>("/project", request, userId = userId)

            response.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(3)
        @DisplayName("Create Project Duplicate Name Error Test")
        fun `should return 409 when create project with duplicate name`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId)

            val projectName = faker.gameOfThrones.houses()
            createAndSaveProject(ownerId = userId, projectName = projectName)

            val request = mapOf("name" to projectName)
            val response = post<String>("/project", request, userId = userId)

            response.statusCode shouldBe HttpStatus.CONFLICT
        }

        @Test
        @Order(4)
        @DisplayName("Get All Projects Successful Test")
        fun `should return 200 when get all projects`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId)

            createAndSaveProject(ownerId = userId)
            createAndSaveProject(ownerId = userId)

            val response = get<String>("/project", userId = userId)

            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONArray("data").length() shouldBe 2
        }

        @Test
        @Order(5)
        @DisplayName("Get All Projects As Member Test")
        fun `should return 200 when get all projects as member`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val memberId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = memberId)

            createAndSaveProject(
                ownerId = ownerId,
                users = listOf(ProjectFactory.createProjectUser(userId = memberId)),
            )

            val response = get<String>("/project", userId = memberId)

            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONArray("data").length() shouldBe 1
        }

        @Test
        @Order(6)
        @DisplayName("Get Project Successful Test")
        fun `should return 200 when get project`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId)

            val project = createAndSaveProject(ownerId = userId)

            val response = get<String>("/project/${project.projectId}", userId = userId)

            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("projectId") shouldBe project.projectId
                data.getString("projectName") shouldBe project.projectName
            }
        }

        @Test
        @Order(7)
        @DisplayName("Get Project Not Found Error Test")
        fun `should return 404 when get project not found`() {
            val userId = IdGenerator.generateId("usr")
            val invalidProjectId = IdGenerator.generateId("prj")

            val response = get<String>("/project/$invalidProjectId", userId = userId)

            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(8)
        @DisplayName("Update Project Successful Test")
        fun `should return 200 when update project`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId)

            val project = createAndSaveProject(ownerId = userId)
            val newName = faker.ancient.god()

            val request = mapOf("name" to newName)
            val response = put<String>("/project/${project.projectId}", request, userId = userId)

            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("projectName") shouldBe newName
            }
        }

        @Test
        @Order(9)
        @DisplayName("Update Project As Editor Test")
        fun `should return 200 when update project as editor`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val editorId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = editorId)

            val project = createAndSaveProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectFactory.createProjectUser(userId = editorId, role = ProjectEntity.ProjectRole.EDITOR)
                ),
            )

            val newName = faker.ancient.god()
            val request = mapOf("name" to newName)
            val response = put<String>("/project/${project.projectId}", request, userId = editorId)

            response.statusCode shouldBe HttpStatus.OK
        }

        @Test
        @Order(10)
        @DisplayName("Update Project No Write Access Error Test")
        fun `should return 403 when update project without write access`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val viewerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = viewerId)

            val project = createAndSaveProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectFactory.createProjectUser(userId = viewerId, role = ProjectEntity.ProjectRole.VIEWER)
                ),
            )

            val request = mapOf("name" to faker.ancient.god())
            val response = put<String>("/project/${project.projectId}", request, userId = viewerId)

            response.statusCode shouldBe HttpStatus.FORBIDDEN
        }

        @Test
        @Order(11)
        @DisplayName("Update Project Not Found Error Test")
        fun `should return 404 when update project not found`() {
            val userId = IdGenerator.generateId("usr")
            val invalidProjectId = IdGenerator.generateId("prj")

            val request = mapOf("name" to faker.ancient.god())
            val response = put<String>("/project/$invalidProjectId", request, userId = userId)

            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(12)
        @DisplayName("Get Project Users Successful Test")
        fun `should return 200 when get project users`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val memberId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = memberId)

            val project = createAndSaveProject(
                ownerId = ownerId,
                users = listOf(ProjectFactory.createProjectUser(userId = memberId)),
            )

            val response = get<String>("/project/${project.projectId}/user", userId = ownerId)

            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONArray("data").length() shouldBe 2
        }

        @Test
        @Order(13)
        @DisplayName("Add User Successful Test")
        fun `should return 201 when add user to project`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val newUserEmail = AuthFactory.generateEmail()
            val newUser = createAndSaveUser(emailAddress = newUserEmail)

            val project = createAndSaveProject(ownerId = ownerId)

            val request = mapOf(
                "emailAddress" to newUserEmail,
                "role" to "VIEWER",
            )
            val response = post<String>("/project/${project.projectId}/user", request, userId = ownerId)

            response.statusCode shouldBe HttpStatus.CREATED
            JSONObject(response.body).getJSONArray("data").length() shouldBe 2

            val updated = projectRepository.findById(project.projectId)
            updated.get().users.any { it.userId == newUser.userId } shouldBe true
        }

        @Test
        @Order(14)
        @DisplayName("Add User Not Owner Error Test")
        fun `should return 403 when add user but not owner`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val editorId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = editorId)

            val newUserEmail = AuthFactory.generateEmail()
            createAndSaveUser(emailAddress = newUserEmail)

            val project = createAndSaveProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectFactory.createProjectUser(userId = editorId, role = ProjectEntity.ProjectRole.EDITOR)
                ),
            )

            val request = mapOf(
                "emailAddress" to newUserEmail,
                "role" to "VIEWER",
            )
            val response = post<String>("/project/${project.projectId}/user", request, userId = editorId)

            response.statusCode shouldBe HttpStatus.FORBIDDEN
        }

        @Test
        @Order(15)
        @DisplayName("Add User Not Found Error Test")
        fun `should return 404 when add user that does not exist`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val project = createAndSaveProject(ownerId = ownerId)

            val request = mapOf(
                "emailAddress" to "nonexistent@example.com",
                "role" to "VIEWER",
            )
            val response = post<String>("/project/${project.projectId}/user", request, userId = ownerId)

            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(16)
        @DisplayName("Add User Already Member Error Test")
        fun `should return 409 when add user already member`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val existingMemberEmail = AuthFactory.generateEmail()
            val existingMember = createAndSaveUser(emailAddress = existingMemberEmail)

            val project = createAndSaveProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectFactory.createProjectUser(userId = existingMember.userId)
                ),
            )

            val request = mapOf(
                "emailAddress" to existingMemberEmail,
                "role" to "EDITOR",
            )
            val response = post<String>("/project/${project.projectId}/user", request, userId = ownerId)

            response.statusCode shouldBe HttpStatus.CONFLICT
        }

        @Test
        @Order(17)
        @DisplayName("Update User Role Successful Test")
        fun `should return 200 when update user role`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val memberId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = memberId)

            val project = createAndSaveProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectFactory.createProjectUser(userId = memberId, role = ProjectEntity.ProjectRole.VIEWER)
                ),
            )

            val request = mapOf(
                "userId" to memberId,
                "role" to "EDITOR",
            )
            val response = put<String>("/project/${project.projectId}/user", request, userId = ownerId)

            response.statusCode shouldBe HttpStatus.OK

            val updated = projectRepository.findById(project.projectId)
            updated.get().users.find { it.userId == memberId }?.role shouldBe ProjectEntity.ProjectRole.EDITOR
        }

        @Test
        @Order(18)
        @DisplayName("Update User Role Not Owner Error Test")
        fun `should return 400 when update user role but not owner`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val editorId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = editorId)

            val viewerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = viewerId)

            val project = createAndSaveProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectFactory.createProjectUser(userId = editorId, role = ProjectEntity.ProjectRole.EDITOR),
                    ProjectFactory.createProjectUser(userId = viewerId, role = ProjectEntity.ProjectRole.VIEWER),
                ),
            )

            val request = mapOf(
                "userId" to viewerId,
                "role" to "EDITOR",
            )
            val response = put<String>("/project/${project.projectId}/user", request, userId = editorId)

            response.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(19)
        @DisplayName("Update User Role To Owner Error Test")
        fun `should return 400 when assign owner role`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val memberId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = memberId)

            val project = createAndSaveProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectFactory.createProjectUser(userId = memberId, role = ProjectEntity.ProjectRole.VIEWER)
                ),
            )

            val request = mapOf(
                "userId" to memberId,
                "role" to "OWNER",
            )
            val response = put<String>("/project/${project.projectId}/user", request, userId = ownerId)

            response.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(20)
        @DisplayName("Update User Role User Not Found Error Test")
        fun `should return 404 when update role for non-member`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val project = createAndSaveProject(ownerId = ownerId)
            val nonMemberId = IdGenerator.generateId("usr")

            val request = mapOf(
                "userId" to nonMemberId,
                "role" to "EDITOR",
            )
            val response = put<String>("/project/${project.projectId}/user", request, userId = ownerId)

            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(21)
        @DisplayName("Leave Project Successful Test")
        fun `should return 204 when leave project`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val memberId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = memberId)

            val project = createAndSaveProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectFactory.createProjectUser(userId = memberId, role = ProjectEntity.ProjectRole.VIEWER)
                ),
            )

            val response = delete<String>("/project/${project.projectId}/user", userId = memberId)

            response.statusCode shouldBe HttpStatus.NO_CONTENT

            val updated = projectRepository.findById(project.projectId)
            updated.get().users.none { it.userId == memberId } shouldBe true
        }

        @Test
        @Order(22)
        @DisplayName("Leave Project Owner Error Test")
        fun `should return 400 when owner tries to leave project`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val project = createAndSaveProject(ownerId = ownerId)

            val response = delete<String>("/project/${project.projectId}/user", userId = ownerId)

            response.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(23)
        @DisplayName("Remove User Successful Test")
        fun `should return 204 when remove user from project`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val memberId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = memberId)

            val project = createAndSaveProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectFactory.createProjectUser(userId = memberId, role = ProjectEntity.ProjectRole.VIEWER)
                ),
            )

            val response = delete<String>("/project/${project.projectId}/user/$memberId", userId = ownerId)

            response.statusCode shouldBe HttpStatus.NO_CONTENT

            val updated = projectRepository.findById(project.projectId)
            updated.get().users.none { it.userId == memberId } shouldBe true
        }

        @Test
        @Order(24)
        @DisplayName("Remove User Not Owner Error Test")
        fun `should return 403 when remove user but not owner`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val editorId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = editorId)

            val viewerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = viewerId)

            val project = createAndSaveProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectFactory.createProjectUser(userId = editorId, role = ProjectEntity.ProjectRole.EDITOR),
                    ProjectFactory.createProjectUser(userId = viewerId, role = ProjectEntity.ProjectRole.VIEWER),
                ),
            )

            val response = delete<String>("/project/${project.projectId}/user/$viewerId", userId = editorId)

            response.statusCode shouldBe HttpStatus.FORBIDDEN
        }

        @Test
        @Order(25)
        @DisplayName("Delete Project Successful Test")
        fun `should return 204 when delete project`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val project = createAndSaveProject(ownerId = ownerId)

            val response = delete<String>("/project/${project.projectId}/delete", userId = ownerId)

            response.statusCode shouldBe HttpStatus.NO_CONTENT
            projectRepository.findById(project.projectId).isPresent shouldBe false
        }

        @Test
        @Order(26)
        @DisplayName("Delete Project Not Owner Error Test")
        fun `should return 403 when delete project but not owner`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val editorId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = editorId)

            val project = createAndSaveProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectFactory.createProjectUser(userId = editorId, role = ProjectEntity.ProjectRole.EDITOR)
                ),
            )

            val response = delete<String>("/project/${project.projectId}/delete", userId = editorId)

            response.statusCode shouldBe HttpStatus.FORBIDDEN
        }

        @Test
        @Order(27)
        @DisplayName("Delete Project Cascades Recordings Test")
        fun `should delete recordings when delete project`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val recording = RecordingFactory.createRecordingEntity(userId = ownerId, projectId = null)
            recordingRepository.save(recording)

            val project = createAndSaveProject(
                ownerId = ownerId,
                recordingIds = listOf(recording.recordingId),
            )

            // Update recording to belong to project
            val updatedRecording = recording.copy(projectId = project.projectId)
            recordingRepository.save(updatedRecording)

            val response = delete<String>("/project/${project.projectId}/delete", userId = ownerId)

            response.statusCode shouldBe HttpStatus.NO_CONTENT
            recordingRepository.findById(recording.recordingId).isPresent shouldBe false
            verify { storageClient.deleteFile(recording.video.key) }
        }

        @Test
        @Order(28)
        @DisplayName("Duplicate Project Successful Test")
        fun `should return 201 when duplicate project`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val project = createAndSaveProject(ownerId = ownerId)

            val response = post<String>("/project/${project.projectId}/duplicate", null, userId = ownerId)

            response.statusCode shouldBe HttpStatus.CREATED
            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("projectId") shouldNotBe project.projectId
                data.getString("ownerId") shouldBe ownerId
            }
        }

        @Test
        @Order(29)
        @DisplayName("Duplicate Project With Recordings Test")
        fun `should duplicate recordings when duplicate project`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val recording = RecordingFactory.createRecordingEntity(
                userId = ownerId,
                projectId = null,
                uploadStatus = RecordingEntity.UploadStatus.COMPLETED,
            )
            recordingRepository.save(recording)

            val project = createAndSaveProject(
                ownerId = ownerId,
                recordingIds = listOf(recording.recordingId),
            )

            val updatedRecording = recording.copy(projectId = project.projectId)
            recordingRepository.save(updatedRecording)

            val response = post<String>("/project/${project.projectId}/duplicate", null, userId = ownerId)

            response.statusCode shouldBe HttpStatus.CREATED

            val duplicatedProjectId = JSONObject(response.body).getJSONObject("data").getString("projectId")
            val duplicatedProject = projectRepository.findById(duplicatedProjectId)
            duplicatedProject.isPresent shouldBe true
            duplicatedProject.get().recordingIds shouldHaveSize 1
            duplicatedProject.get().recordingIds.first() shouldNotBe recording.recordingId
        }

        @Test
        @Order(30)
        @DisplayName("Duplicate Project Not Member Error Test")
        fun `should return 403 when duplicate project but not member`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val nonMemberId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = nonMemberId)

            val project = createAndSaveProject(ownerId = ownerId)

            val response = post<String>("/project/${project.projectId}/duplicate", null, userId = nonMemberId)

            response.statusCode shouldBe HttpStatus.FORBIDDEN
        }

        @Test
        @Order(31)
        @DisplayName("Move Recordings To Project Successful Test")
        fun `should return 200 when move recordings to project`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val recording = RecordingFactory.createRecordingEntity(
                userId = ownerId,
                projectId = null,
            )
            recordingRepository.save(recording)

            val targetProject = createAndSaveProject(ownerId = ownerId)

            val request = mapOf(
                "recordingIds" to listOf(recording.recordingId),
                "targetProjectId" to targetProject.projectId,
            )
            val response = put<String>("/project/recording", request, userId = ownerId)

            response.statusCode shouldBe HttpStatus.OK

            val updatedRecording = recordingRepository.findById(recording.recordingId)
            updatedRecording.get().projectId shouldBe targetProject.projectId

            val updatedProject = projectRepository.findById(targetProject.projectId)
            updatedProject.get().recordingIds.contains(recording.recordingId) shouldBe true
        }

        @Test
        @Order(32)
        @DisplayName("Move Recordings Between Projects Test")
        fun `should return 200 when move recordings between projects`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val sourceProject = createAndSaveProject(ownerId = ownerId)

            val recording = RecordingFactory.createRecordingEntity(
                userId = ownerId,
                projectId = sourceProject.projectId,
            )
            recordingRepository.save(recording)

            // Update source project with recording
            val updatedSourceProject = sourceProject.copy(recordingIds = listOf(recording.recordingId))
            projectRepository.save(updatedSourceProject)

            val targetProject = createAndSaveProject(ownerId = ownerId)

            val request = mapOf(
                "recordingIds" to listOf(recording.recordingId),
                "targetProjectId" to targetProject.projectId,
            )
            val response = put<String>("/project/recording", request, userId = ownerId)

            response.statusCode shouldBe HttpStatus.OK

            // Verify source project no longer has recording
            val source = projectRepository.findById(sourceProject.projectId)
            source.get().recordingIds.contains(recording.recordingId) shouldBe false

            // Verify target project has recording
            val target = projectRepository.findById(targetProject.projectId)
            target.get().recordingIds.contains(recording.recordingId) shouldBe true
        }

        @Test
        @Order(33)
        @DisplayName("Move Recordings To Unassigned Test")
        fun `should return 200 when move recordings to unassigned`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val sourceProject = createAndSaveProject(ownerId = ownerId)

            val recording = RecordingFactory.createRecordingEntity(
                userId = ownerId,
                projectId = sourceProject.projectId,
            )
            recordingRepository.save(recording)

            val updatedSourceProject = sourceProject.copy(recordingIds = listOf(recording.recordingId))
            projectRepository.save(updatedSourceProject)

            val request = mapOf(
                "recordingIds" to listOf(recording.recordingId),
                "targetProjectId" to null,
            )
            val response = put<String>("/project/recording", request, userId = ownerId)

            response.statusCode shouldBe HttpStatus.OK

            val updatedRecording = recordingRepository.findById(recording.recordingId)
            updatedRecording.get().projectId shouldBe null
        }

        @Test
        @Order(34)
        @DisplayName("Move Recordings No Write Access To Source Error Test")
        fun `should return 403 when move recordings without source write access`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val viewerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = viewerId)

            val sourceProject = createAndSaveProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectFactory.createProjectUser(userId = viewerId, role = ProjectEntity.ProjectRole.VIEWER)
                ),
            )

            val recording = RecordingFactory.createRecordingEntity(
                userId = ownerId,
                projectId = sourceProject.projectId,
            )
            recordingRepository.save(recording)

            val updatedSourceProject = sourceProject.copy(recordingIds = listOf(recording.recordingId))
            projectRepository.save(updatedSourceProject)

            val targetProject = createAndSaveProject(
                ownerId = viewerId,
            )

            val request = mapOf(
                "recordingIds" to listOf(recording.recordingId),
                "targetProjectId" to targetProject.projectId,
            )
            val response = put<String>("/project/recording", request, userId = viewerId)

            response.statusCode shouldBe HttpStatus.FORBIDDEN
        }

        @Test
        @Order(35)
        @DisplayName("Move Recordings No Write Access To Target Error Test")
        fun `should return 403 when move recordings without target write access`() {
            val ownerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = ownerId)

            val viewerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = viewerId)

            val recording = RecordingFactory.createRecordingEntity(
                userId = ownerId,
                projectId = null,
            )
            recordingRepository.save(recording)

            val targetProject = createAndSaveProject(
                ownerId = ownerId,
                users = listOf(
                    ProjectFactory.createProjectUser(userId = viewerId, role = ProjectEntity.ProjectRole.VIEWER)
                ),
            )

            val request = mapOf(
                "recordingIds" to listOf(recording.recordingId),
                "targetProjectId" to targetProject.projectId,
            )
            val response = put<String>("/project/recording", request, userId = viewerId)

            response.statusCode shouldBe HttpStatus.FORBIDDEN
        }
    }
}


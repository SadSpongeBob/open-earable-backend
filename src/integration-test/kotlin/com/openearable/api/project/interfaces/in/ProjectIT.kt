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
import com.openearable.api.project.model.http.AddProjectUserRequest
import com.openearable.api.project.model.http.CreateProjectRequest
import com.openearable.api.project.model.http.MoveRecordingRequest
import com.openearable.api.project.model.http.UpdateProjectRequest
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.user.interfaces.out.UserRepository
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.every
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
    @Autowired private lateinit var recordingRepository: RecordingRepository
    @Autowired private lateinit var userFactory: IntegrationUserFactory

    @MockkBean @Autowired private lateinit var storageClient: StorageClient

    @BeforeEach
    fun mockStorage() {
        every { storageClient.generateGetUrl(any(), any()) } returns faker.internet.domain()
        every { storageClient.generatePutUrl(any(), any()) } answers
            {
                com.openearable.api.storage.model.dto.PresignedPut(
                    url = faker.internet.domain(),
                    requiredHeaders = mapOf("Content-Type" to "video/mp4"),
                    key = firstArg(),
                )
            }
        every { storageClient.deleteFile(any()) } returns Unit
        every { storageClient.copyFile(any(), any()) } returns Unit
    }

    private fun registerUser(
        userId: String = IdGenerator.generateId("usr"),
        emailAddress: String = AuthFactory.generateEmail(),
        password: String = faker.random.randomString(length = 10) + "A1!",
    ) = userRepository.save(
        userFactory.createUserEntity(
            userId = userId,
            emailAddress = emailAddress,
            password = password,
        )
    )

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
            val entity =
                ProjectFactory.createProjectEntity(ownerId = ownerId, recordingIds = emptyList())

            projectRepository.save(entity)

            val loaded = projectRepository.findById(entity.projectId)
            loaded.isPresent shouldBe true
            loaded.get().projectId shouldBe entity.projectId
            loaded.get().ownerId shouldBe ownerId
        }

        @Test
        @Order(2)
        @DisplayName("Find All Projects By User Test")
        fun `should find all projects by user id test`() {
            val ownerId = IdGenerator.generateId("usr")

            val first =
                ProjectFactory.createProjectEntity(ownerId = ownerId, recordingIds = emptyList())
            val second =
                ProjectFactory.createProjectEntity(ownerId = ownerId, recordingIds = emptyList())
            projectRepository.save(first)
            projectRepository.save(second)

            val loaded = projectRepository.findAllByUserId(ownerId)
            loaded.size shouldBe 2
        }

        @Test
        @Order(3)
        @DisplayName("Project Delete Test")
        fun `should delete project test`() {
            val entity =
                ProjectFactory.createProjectEntity(recordingIds = emptyList())
            projectRepository.save(entity)

            projectRepository.delete(entity)

            projectRepository.findById(entity.projectId).isPresent shouldBe false
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(2)
    @DisplayName("Controller Test")
    inner class ControllerTest {
        @Test
        @Order(1)
        @DisplayName("Create Project Successful Test")
        fun `should return 201 when create project`() {
            val userId = IdGenerator.generateId("usr")
            registerUser(userId = userId)

            val projectName = faker.funnyName.name()
            val request = CreateProjectRequest(name = projectName)

            val response = post<String>("/project", request, userId = userId)
            response.statusCode shouldBe HttpStatus.CREATED
            val projectId = JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("projectId") shouldNotBe null
                data.getString("name") shouldBe projectName
                data.getString("ownerId") shouldBe userId
                data.getString("projectId")
            }

            val savedProject = projectRepository.findById(projectId)
            savedProject.isPresent shouldBe true
            savedProject.get().projectName shouldBe projectName
            savedProject.get().ownerId shouldBe userId
        }

        @Test
        @Order(2)
        @DisplayName("Create Project Bad Request Error Test")
        fun `should return 400 when create project with blank name`() {
            val userId = IdGenerator.generateId("usr")
            registerUser(userId = userId)

            val request = CreateProjectRequest(name = "")

            val response = post<String>("/project", request, userId = userId)
            response.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(3)
        @DisplayName("Get All Projects Successful Test")
        fun `should return 200 when get all projects`() {
            val userId = IdGenerator.generateId("usr")
            registerUser(userId = userId)

            val first =
                ProjectFactory.createProjectEntity(
                    ownerId = userId,
                    users = emptyList(),
                    recordingIds = emptyList(),
                )
            val second =
                ProjectFactory.createProjectEntity(
                    ownerId = userId,
                    users = emptyList(),
                    recordingIds = emptyList(),
                )
            projectRepository.save(first)
            projectRepository.save(second)

            val response = get<String>("/project", userId = userId)
            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONArray("data").length() shouldBe 2
        }

        @Test
        @Order(4)
        @DisplayName("Get Project Successful Test")
        fun `should return 200 when get project`() {
            val userId = IdGenerator.generateId("usr")
            registerUser(userId = userId)

            val entity =
                ProjectFactory.createProjectEntity(
                    ownerId = userId,
                    users = emptyList(),
                    recordingIds = emptyList(),
                )
            projectRepository.save(entity)

            val response = get<String>("/project/${entity.projectId}", userId = userId)
            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("projectId") shouldBe entity.projectId
                data.getString("ownerId") shouldBe userId
            }
        }

        @Test
        @Order(5)
        @DisplayName("Get Project Not Found Error Test")
        fun `should return 404 when get project`() {
            val nonExistentId = IdGenerator.generateId("prj")
            val response = get<String>("/project/$nonExistentId")
            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(6)
        @DisplayName("Update Project Successful Test")
        fun `should return 200 when update project`() {
            val userId = IdGenerator.generateId("usr")
            registerUser(userId = userId)

            val entity =
                ProjectFactory.createProjectEntity(
                    ownerId = userId,
                    users = emptyList(),
                    recordingIds = emptyList(),
                )
            projectRepository.save(entity)

            val updatedName = faker.funnyName.name()
            val request = UpdateProjectRequest(name = updatedName)

            val response =
                put<String>("/project/${entity.projectId}", request, userId = userId)
            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("name") shouldBe updatedName
            }

            val updatedProject = projectRepository.findById(entity.projectId)
            updatedProject.isPresent shouldBe true
            updatedProject.get().projectName shouldBe updatedName
            updatedProject.get().ownerId shouldBe userId
        }

        @Test
        @Order(7)
        @DisplayName("Update Project Bad Request Error Test")
        fun `should return 400 when update project with blank name`() {
            val userId = IdGenerator.generateId("usr")
            registerUser(userId = userId)

            val entity =
                ProjectFactory.createProjectEntity(
                    ownerId = userId,
                    users = emptyList(),
                    recordingIds = emptyList(),
                )
            projectRepository.save(entity)

            val originalName = entity.projectName
            val request = UpdateProjectRequest(name = "")

            val response =
                put<String>("/project/${entity.projectId}", request, userId = userId)
            response.statusCode shouldBe HttpStatus.BAD_REQUEST

            val unchangedProject = projectRepository.findById(entity.projectId)
            unchangedProject.isPresent shouldBe true
            unchangedProject.get().projectName shouldBe originalName
        }

        @Test
        @Order(8)
        @DisplayName("Update Project Not Found Error Test")
        fun `should return 404 when update project`() {
            val nonExistentId = IdGenerator.generateId("prj")
            val request = UpdateProjectRequest(name = faker.funnyName.name())

            val response = put<String>("/project/$nonExistentId", request)
            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(9)
        @DisplayName("Delete Project Successful Test")
        fun `should return 204 when delete project`() {
            val userId = IdGenerator.generateId("usr")
            registerUser(userId = userId)

            val entity =
                ProjectFactory.createProjectEntity(
                    ownerId = userId,
                    users = emptyList(),
                    recordingIds = emptyList(),
                )
            projectRepository.save(entity)

            val response =
                delete<String>("/project/${entity.projectId}/delete", userId = userId)
            response.statusCode shouldBe HttpStatus.NO_CONTENT

            val deletedProject = projectRepository.findById(entity.projectId)
            deletedProject.isPresent shouldBe false
        }

        @Test
        @Order(10)
        @DisplayName("Delete Project Not Found Error Test")
        fun `should return 404 when delete project`() {
            val nonExistentId = IdGenerator.generateId("prj")
            val response = delete<String>("/project/$nonExistentId/delete")
            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(11)
        @DisplayName("Add User To Project Successful Test")
        fun `should return 201 when add user to project`() {
            val ownerId = IdGenerator.generateId("usr")
            registerUser(userId = ownerId)

            val newUser = registerUser()

            val entity =
                ProjectFactory.createProjectEntity(
                    ownerId = ownerId,
                    users = emptyList(),
                    recordingIds = emptyList(),
                )
            projectRepository.save(entity)

            val request =
                AddProjectUserRequest(
                    emailAddress = newUser.emailAddress,
                    role = ProjectEntity.ProjectRole.VIEWER,
                )

            val response =
                post<String>("/project/${entity.projectId}/user", request, userId = ownerId)
            response.statusCode shouldBe HttpStatus.CREATED

            val updatedProject = projectRepository.findById(entity.projectId)
            updatedProject.isPresent shouldBe true
            updatedProject.get().users.any { it.userId == newUser.userId } shouldBe true
            updatedProject.get().users.first { it.userId == newUser.userId }.role shouldBe ProjectEntity.ProjectRole.VIEWER
        }

        @Test
        @Order(12)
        @DisplayName("Add User To Project Not Found Error Test")
        fun `should return 404 when add user to invalid project`() {
            val ownerId = IdGenerator.generateId("usr")
            registerUser(userId = ownerId)

            val nonExistentId = IdGenerator.generateId("prj")
            val request =
                AddProjectUserRequest(
                    emailAddress = AuthFactory.generateEmail(),
                    role = ProjectEntity.ProjectRole.VIEWER,
                )

            val response =
                post<String>("/project/$nonExistentId/user", request, userId = ownerId)
            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(13)
        @DisplayName("Get Project Users Successful Test")
        fun `should return 200 when get project users`() {
            val ownerId = IdGenerator.generateId("usr")
            registerUser(userId = ownerId)

            val entity =
                ProjectFactory.createProjectEntity(
                    ownerId = ownerId,
                    users = emptyList(),
                    recordingIds = emptyList(),
                )
            projectRepository.save(entity)

            val response =
                get<String>("/project/${entity.projectId}/user", userId = ownerId)
            response.statusCode shouldBe HttpStatus.OK
        }

        @Test
        @Order(14)
        @DisplayName("Get Project Users Not Found Error Test")
        fun `should return 404 when get users of invalid project`() {
            val nonExistentId = IdGenerator.generateId("prj")
            val response = get<String>("/project/$nonExistentId/user")
            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(15)
        @DisplayName("Leave Project Successful Test")
        fun `should return 204 when leave project`() {
            val ownerId = IdGenerator.generateId("usr")
            registerUser(userId = ownerId)

            val memberId = IdGenerator.generateId("usr")
            registerUser(userId = memberId)

            val entity =
                ProjectFactory.createProjectEntity(
                    ownerId = ownerId,
                    users =
                        listOf(
                            ProjectFactory.createProjectUser(
                                userId = memberId,
                                role = ProjectEntity.ProjectRole.VIEWER,
                            )
                        ),
                    recordingIds = emptyList(),
                )
            projectRepository.save(entity)

            val response =
                delete<String>("/project/${entity.projectId}/user", userId = memberId)
            response.statusCode shouldBe HttpStatus.NO_CONTENT

            val updatedProject = projectRepository.findById(entity.projectId)
            updatedProject.isPresent shouldBe true
            updatedProject.get().users.any { it.userId == memberId } shouldBe false
        }


        @Test
        @Order(17)
        @DisplayName("Duplicate Project Not Found Error Test")
        fun `should return 404 when duplicate invalid project`() {
            val nonExistentId = IdGenerator.generateId("prj")
            val response = post<String>("/project/$nonExistentId/duplicate", null)
            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(18)
        @DisplayName("Move Recordings Successful Test")
        fun `should return 200 when move recordings`() {
            val userId = IdGenerator.generateId("usr")
            registerUser(userId = userId)

            val recording =
                RecordingFactory.createRecordingEntity(userId = userId, projectId = null)
            recordingRepository.save(recording)

            val targetProject =
                ProjectFactory.createProjectEntity(
                    ownerId = userId,
                    users = emptyList(),
                    recordingIds = emptyList(),
                )
            projectRepository.save(targetProject)

            val request =
                MoveRecordingRequest(
                    recordingIds = listOf(recording.recordingId),
                    targetProjectId = targetProject.projectId,
                )

            val response = put<String>("/project/recording", request, userId = userId)
            response.statusCode shouldBe HttpStatus.OK

            val movedRecording = recordingRepository.findById(recording.recordingId)
            movedRecording.isPresent shouldBe true
            movedRecording.get().projectId shouldBe targetProject.projectId

            val updatedProject = projectRepository.findById(targetProject.projectId)
            updatedProject.isPresent shouldBe true
            updatedProject.get().recordingIds shouldBe listOf(recording.recordingId)
        }
    }
}



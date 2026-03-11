package com.openearable.api.user.interfaces.`in`

import com.ninjasquad.springmockk.MockkBean
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.factories.AuthFactory
import com.openearable.api.factories.IntegrationUserFactory
import com.openearable.api.factories.ProjectFactory
import com.openearable.api.factories.RecordingFactory
import com.openearable.api.infrastructure.RestTestClient
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.storage.model.dto.FileMetadata
import com.openearable.api.storage.model.dto.PresignedPut
import com.openearable.api.user.interfaces.out.UserRepository
import com.openearable.api.user.model.entity.UserEntity
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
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
@DisplayName("User Module Integration Tester")
class UserIT : RestTestClient() {
    @Autowired private lateinit var userRepository: UserRepository
    @Autowired private lateinit var userFactory: IntegrationUserFactory
    @Autowired private lateinit var projectRepository: ProjectRepository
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

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(1)
    @DisplayName("Repository Test")
    inner class RepositoryTest {
        @Test
        @Order(1)
        @DisplayName("User Save + Load Trip Test")
        fun `user save + load test`() {
            val userId = IdGenerator.generateId("usr")
            val email = AuthFactory.generateEmail()

            val userEntity = userFactory.createUserEntity(
                userId = userId,
                emailAddress = email,
            )
            userRepository.save(userEntity)

            val loaded = userRepository.findById(userId)

            loaded.isPresent shouldBe true
            loaded.get().userId shouldBe userId
            loaded.get().emailAddress shouldBe email.lowercase()
        }

        @Test
        @Order(2)
        @DisplayName("User Find By Email Test")
        fun `should find user by email test`() {
            val email = AuthFactory.generateEmail()

            val userEntity = userFactory.createUserEntity(emailAddress = email)
            userRepository.save(userEntity)

            val loaded = userRepository.findByEmailAddress(email.lowercase())

            loaded.isPresent shouldBe true
            loaded.get().emailAddress shouldBe email.lowercase()
        }

        @Test
        @Order(3)
        @DisplayName("User Delete Test")
        fun `should delete user test`() {
            val userId = IdGenerator.generateId("usr")

            val userEntity = userFactory.createUserEntity(userId = userId)
            userRepository.save(userEntity)

            userRepository.deleteById(userId)

            userRepository.findById(userId).isPresent shouldBe false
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
        }

        @Test
        @Order(1)
        @DisplayName("Get User Successful Test")
        fun `should return 200 when get user`() {
            val userId = IdGenerator.generateId("usr")
            val email = AuthFactory.generateEmail()
            createAndSaveUser(userId = userId, emailAddress = email)

            val response = get<String>("/user", userId = userId)

            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("userId") shouldBe userId
                data.getString("emailAddress") shouldBe email.lowercase()
                data.isNull("photoUrl") shouldBe true
            }
        }

        @Test
        @Order(2)
        @DisplayName("Get User With Photo Test")
        fun `should return 200 with photoUrl when user has picture`() {
            val userId = IdGenerator.generateId("usr")
            val pictureKey = "users/$userId/profile_picture.jpg"
            createAndSaveUser(userId = userId, pictureKey = pictureKey)

            val response = get<String>("/user", userId = userId)

            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("userId") shouldBe userId
                data.isNull("photoUrl") shouldBe false
            }
        }

        @Test
        @Order(3)
        @DisplayName("Get User Unauthenticated Error Test")
        fun `should return 401 when get user without auth`() {
            val response = get<String>("/user", userId = null)

            response.statusCode shouldBe HttpStatus.UNAUTHORIZED
        }

        @Test
        @Order(4)
        @DisplayName("Upload Photo Successful Test")
        fun `should return 200 when upload photo`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId)

            val request = mapOf("contentType" to "JPEG")
            val response = post<String>("/user/photo", request, userId = userId)

            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("key") shouldContain userId
                data.getString("uploadUrl") shouldNotBe null
                data.getJSONObject("requiredHeaders").getString("Content-Type") shouldBe "image/jpeg"
            }
        }

        @Test
        @Order(5)
        @DisplayName("Upload Photo PNG Test")
        fun `should return 200 when upload photo with PNG`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId)

            val request = mapOf("contentType" to "PNG")
            val response = post<String>("/user/photo", request, userId = userId)

            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getJSONObject("requiredHeaders").getString("Content-Type") shouldBe "image/png"
            }
        }

        @Test
        @Order(6)
        @DisplayName("Upload Photo Invalid Content Type Error Test")
        fun `should return 400 when upload photo with invalid content type`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId)

            val request = mapOf("contentType" to "MP4")
            val response = post<String>("/user/photo", request, userId = userId)

            response.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(7)
        @DisplayName("Complete Photo Upload Successful Test")
        fun `should return 200 when complete photo upload`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId)

            val key = "users/$userId/profile_picture.jpg"
            every { storageClient.getFileMetadata(key) } returns FileMetadata(
                contentType = "image/jpeg",
                sizeBytes = 1024L,
            )

            val request = mapOf("key" to key)
            val response = put<String>("/user/photo/complete", request, userId = userId)

            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("userId") shouldBe userId
                data.isNull("photoUrl") shouldBe false
            }

            val updated = userRepository.findById(userId)
            updated.isPresent shouldBe true
            updated.get().pictureKey shouldBe key
        }

        @Test
        @Order(8)
        @DisplayName("Complete Photo Upload Replaces Old Photo Test")
        fun `should delete old photo when completing new photo upload`() {
            val userId = IdGenerator.generateId("usr")
            val oldPictureKey = "users/$userId/old_profile_picture.jpg"
            createAndSaveUser(userId = userId, pictureKey = oldPictureKey)

            val newKey = "users/$userId/profile_picture.jpg"
            every { storageClient.getFileMetadata(newKey) } returns FileMetadata(
                contentType = "image/jpeg",
                sizeBytes = 1024L,
            )

            val request = mapOf("key" to newKey)
            val response = put<String>("/user/photo/complete", request, userId = userId)

            response.statusCode shouldBe HttpStatus.OK
            verify { storageClient.deleteFile(oldPictureKey) }

            val updated = userRepository.findById(userId)
            updated.get().pictureKey shouldBe newKey
        }

        @Test
        @Order(9)
        @DisplayName("Complete Photo Upload Unfinalized Error Test")
        fun `should return 400 when file not finalized`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId)

            val key = "users/$userId/profile_picture.jpg"
            every { storageClient.getFileMetadata(key) } returns null

            val request = mapOf("key" to key)
            val response = put<String>("/user/photo/complete", request, userId = userId)

            response.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(10)
        @DisplayName("Complete Photo Upload Zero Size Error Test")
        fun `should return 400 when file size is zero`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId)

            val key = "users/$userId/profile_picture.jpg"
            every { storageClient.getFileMetadata(key) } returns FileMetadata(
                contentType = "image/jpeg",
                sizeBytes = 0L,
            )

            val request = mapOf("key" to key)
            val response = put<String>("/user/photo/complete", request, userId = userId)

            response.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(11)
        @DisplayName("Remove Photo Successful Test")
        fun `should return 204 when remove photo`() {
            val userId = IdGenerator.generateId("usr")
            val pictureKey = "users/$userId/profile_picture.jpg"
            createAndSaveUser(userId = userId, pictureKey = pictureKey)

            val response = delete<String>("/user/photo", userId = userId)

            response.statusCode shouldBe HttpStatus.NO_CONTENT
            verify { storageClient.deleteFile(pictureKey) }

            val updated = userRepository.findById(userId)
            updated.isPresent shouldBe true
            updated.get().pictureKey shouldBe null
        }

        @Test
        @Order(12)
        @DisplayName("Remove Photo When No Photo Exists Test")
        fun `should return 204 when remove photo but no photo exists`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId, pictureKey = null)

            val response = delete<String>("/user/photo", userId = userId)

            response.statusCode shouldBe HttpStatus.NO_CONTENT
        }

        @Test
        @Order(13)
        @DisplayName("Delete Account Successful Test")
        fun `should return 204 when delete account`() {
            val userId = IdGenerator.generateId("usr")
            val pictureKey = "users/$userId/profile_picture.jpg"
            createAndSaveUser(userId = userId, pictureKey = pictureKey)

            val response = delete<String>("/user", userId = userId)

            response.statusCode shouldBe HttpStatus.NO_CONTENT
            verify { storageClient.deleteFile(pictureKey) }

            userRepository.findById(userId).isPresent shouldBe false
        }

        @Test
        @Order(14)
        @DisplayName("Delete Account Deletes Owned Projects Test")
        fun `should delete owned projects when delete account`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId)

            val project = ProjectFactory.createProjectEntity(
                ownerId = userId,
                recordingIds = emptyList(),
                users = emptyList(),
            )
            projectRepository.save(project)

            every { storageClient.getFileMetadata(any()) } returns FileMetadata(
                contentType = "video/mp4",
                sizeBytes = 1024L,
            )

            val response = delete<String>("/user", userId = userId)

            response.statusCode shouldBe HttpStatus.NO_CONTENT
            userRepository.findById(userId).isPresent shouldBe false
            projectRepository.findById(project.projectId).isPresent shouldBe false
        }

        @Test
        @Order(15)
        @DisplayName("Delete Account Removes User From Participating Projects Test")
        fun `should remove user from participating projects when delete account`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId)

            val otherOwnerId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = otherOwnerId)

            val project = ProjectFactory.createProjectEntity(
                ownerId = otherOwnerId,
                recordingIds = emptyList(),
                users = listOf(
                    ProjectFactory.createProjectUser(userId = userId),
                ),
            )
            projectRepository.save(project)

            val response = delete<String>("/user", userId = userId)

            response.statusCode shouldBe HttpStatus.NO_CONTENT

            val updatedProject = projectRepository.findById(project.projectId)
            updatedProject.isPresent shouldBe true
            updatedProject.get().users.none { it.userId == userId } shouldBe true
        }

        @Test
        @Order(16)
        @DisplayName("Delete Account Deletes Orphaned Recordings Test")
        fun `should delete orphaned recordings when delete account`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId)

            val orphanedRecording = RecordingFactory.createRecordingEntity(
                userId = userId,
                projectId = null,
            )
            recordingRepository.save(orphanedRecording)

            every { storageClient.getFileMetadata(any()) } returns FileMetadata(
                contentType = "video/mp4",
                sizeBytes = 1024L,
            )

            val response = delete<String>("/user", userId = userId)

            response.statusCode shouldBe HttpStatus.NO_CONTENT
            recordingRepository.findById(orphanedRecording.recordingId).isPresent shouldBe false
        }

        @Test
        @Order(17)
        @DisplayName("Delete Account Without Photo Test")
        fun `should return 204 when delete account without photo`() {
            val userId = IdGenerator.generateId("usr")
            createAndSaveUser(userId = userId, pictureKey = null)

            val response = delete<String>("/user", userId = userId)

            response.statusCode shouldBe HttpStatus.NO_CONTENT
            userRepository.findById(userId).isPresent shouldBe false
        }
    }
}


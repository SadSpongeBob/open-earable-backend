package com.openearable.api.user.interfaces.`in`

import com.ninjasquad.springmockk.MockkBean
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.factories.AuthFactory
import com.openearable.api.factories.IntegrationUserFactory
import com.openearable.api.infrastructure.RestTestClient
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.storage.model.dto.FileMetadata
import com.openearable.api.storage.model.dto.PresignedPut
import com.openearable.api.user.interfaces.out.UserRepository
import com.openearable.api.user.model.http.CompletePhotoUploadRequest
import com.openearable.api.user.model.http.UploadPhotoRequest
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
@DisplayName("User Module Integration Tester")
class UserIT : RestTestClient() {
    @Autowired private lateinit var userRepository: UserRepository
    @Autowired private lateinit var userFactory: IntegrationUserFactory

    @MockkBean @Autowired private lateinit var storageClient: StorageClient

    @BeforeEach
    fun mockStorage() {
        every { storageClient.generateGetUrl(any(), any()) } returns faker.internet.domain()
        every { storageClient.generatePutUrl(any(), any()) } answers
            {
                val key = firstArg<String>()
                val contentType = secondArg<RecordingEntity.ContentType>()
                PresignedPut(
                    url = faker.internet.domain(),
                    requiredHeaders = mapOf("Content-Type" to contentType.mime),
                    key = key,
                )
            }
        every { storageClient.deleteFile(any()) } returns Unit
        every { storageClient.getFileMetadata(any()) } returns
            FileMetadata(
                contentType = RecordingEntity.ContentType.JPEG.mime,
                sizeBytes = faker.random.nextLong(1_000_000L),
            )
    }

    private fun registerUser(
        userId: String = IdGenerator.generateId("usr"),
        emailAddress: String = AuthFactory.generateEmail(),
        password: String = "StrongPassword123!",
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
        @DisplayName("User Save + Load Trip Test")
        fun `user save + load test`() {
            val userId = IdGenerator.generateId("usr")
            val emailAddress = AuthFactory.generateEmail()

            val entity =
                userFactory.createUserEntity(userId = userId, emailAddress = emailAddress)
            userRepository.save(entity)

            val loaded = userRepository.findById(userId)
            loaded.isPresent shouldBe true
            loaded.get().userId shouldBe userId
            loaded.get().emailAddress shouldBe emailAddress.trim().lowercase()
        }

        @Test
        @Order(2)
        @DisplayName("Find User By Email Test")
        fun `should find user by email address test`() {
            val emailAddress = AuthFactory.generateEmail()

            val entity = userFactory.createUserEntity(emailAddress = emailAddress)
            userRepository.save(entity)

            val loaded = userRepository.findByEmailAddress(emailAddress.trim().lowercase())
            loaded.isPresent shouldBe true
            loaded.get().emailAddress shouldBe emailAddress.trim().lowercase()
        }

        @Test
        @Order(3)
        @DisplayName("User Delete Test")
        fun `should delete user test`() {
            val userId = IdGenerator.generateId("usr")

            val entity = userFactory.createUserEntity(userId = userId)
            userRepository.save(entity)

            userRepository.deleteById(userId)

            userRepository.findById(userId).isPresent shouldBe false
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(2)
    @DisplayName("Controller Test")
    inner class ControllerTest {
        @Test
        @Order(1)
        @DisplayName("Get User Successful Test")
        fun `should return 200 when get user`() {
            val userId = IdGenerator.generateId("usr")
            val emailAddress = AuthFactory.generateEmail()
            registerUser(userId = userId, emailAddress = emailAddress)

            val response = get<String>("/user", userId = userId)
            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("userId") shouldBe userId
                data.getString("emailAddress") shouldBe emailAddress.trim().lowercase()
            }
        }

        @Test
        @Order(2)
        @DisplayName("Get User Not Found Error Test")
        fun `should return 404 when get nonexistent user`() {
            val userId = IdGenerator.generateId("usr")

            val response = get<String>("/user", userId = userId)
            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(3)
        @DisplayName("Upload Photo Successful Test")
        fun `should return 200 when upload photo`() {
            val userId = IdGenerator.generateId("usr")
            registerUser(userId = userId)

            val request = UploadPhotoRequest(contentType = RecordingEntity.ContentType.JPEG)

            val response = post<String>("/user/photo", request, userId = userId)
            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONObject("data").let { data ->
                data.getString("key") shouldNotBe null
                data.getString("uploadUrl") shouldNotBe null
            }
        }

        @Test
        @Order(4)
        @DisplayName("Upload Photo Bad Request Error Test")
        fun `should return 400 when upload photo with invalid content type`() {
            val userId = IdGenerator.generateId("usr")
            registerUser(userId = userId)

            val request = UploadPhotoRequest(contentType = RecordingEntity.ContentType.MP4)

            val response = post<String>("/user/photo", request, userId = userId)
            response.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(5)
        @DisplayName("Complete Photo Upload Successful Test")
        fun `should return 200 when complete photo upload`() {
            val userId = IdGenerator.generateId("usr")
            registerUser(userId = userId)

            val request = CompletePhotoUploadRequest(key = "users/$userId/photo.jpg")

            val response = put<String>("/user/photo/complete", request, userId = userId)
            response.statusCode shouldBe HttpStatus.OK
        }

        @Test
        @Order(6)
        @DisplayName("Remove Photo Successful Test")
        fun `should return 204 when remove photo`() {
            val userId = IdGenerator.generateId("usr")
            val user = registerUser(userId = userId)
            user.pictureKey = "users/$userId/photo.jpg"
            userRepository.save(user)

            val response = delete<String>("/user/photo", userId = userId)
            response.statusCode shouldBe HttpStatus.NO_CONTENT
        }

        @Test
        @Order(7)
        @DisplayName("Delete Account Successful Test")
        fun `should return 204 when delete account`() {
            val userId = IdGenerator.generateId("usr")
            registerUser(userId = userId)

            val response = delete<String>("/user", userId = userId)
            response.statusCode shouldBe HttpStatus.NO_CONTENT

            userRepository.findById(userId).isPresent shouldBe false
        }

        @Test
        @Order(8)
        @DisplayName("Delete Account Not Found Error Test")
        fun `should return 404 when delete nonexistent account`() {
            val userId = IdGenerator.generateId("usr")

            val response = delete<String>("/user", userId = userId)
            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(9)
        @DisplayName("Full Auth Workflow: Register Then Get User Test")
        fun `should register and then retrieve user profile`() {
            val signUpRequest = AuthFactory.createSignupRequest()

            val registerResponse = post<String>("/auth/register", signUpRequest, null)
            registerResponse.statusCode shouldBe HttpStatus.OK

            val tokenData = JSONObject(registerResponse.body).getJSONObject("data")
            val accessToken = tokenData.getString("accessToken")
            accessToken shouldNotBe null

            // Extract user ID from token to query
            // Since the register endpoint returns tokens, we verify the user was persisted
            val userByEmail =
                userRepository.findByEmailAddress(signUpRequest.emailAddress.trim().lowercase())
            userByEmail.isPresent shouldBe true

            val userId = userByEmail.get().userId
            val getResponse = get<String>("/user", userId = userId)
            getResponse.statusCode shouldBe HttpStatus.OK
            JSONObject(getResponse.body).getJSONObject("data").let { data ->
                data.getString("name") shouldBe signUpRequest.name
                data.getString("emailAddress") shouldBe
                    signUpRequest.emailAddress.trim().lowercase()
            }
        }

        @Test
        @Order(10)
        @DisplayName("Full Auth Workflow: Register, Update, Then Get User Test")
        fun `should register update profile and then retrieve updated user`() {
            val signUpRequest = AuthFactory.createSignupRequest()

            val registerResponse = post<String>("/auth/register", signUpRequest, null)
            registerResponse.statusCode shouldBe HttpStatus.OK

            val userByEmail =
                userRepository.findByEmailAddress(signUpRequest.emailAddress.trim().lowercase())
            userByEmail.isPresent shouldBe true
            val userId = userByEmail.get().userId

            val updateRequest = AuthFactory.createUpdateProfileRequest()
            val updateResponse = put<String>("/auth/update", updateRequest, userId = userId)
            updateResponse.statusCode shouldBe HttpStatus.NO_CONTENT

            val getResponse = get<String>("/user", userId = userId)
            getResponse.statusCode shouldBe HttpStatus.OK
            JSONObject(getResponse.body).getJSONObject("data").let { data ->
                data.getString("name") shouldBe updateRequest.name
                data.getString("emailAddress") shouldBe
                    updateRequest.emailAddress.trim().lowercase()
            }
        }

        @Test
        @Order(11)
        @DisplayName("Full Auth Workflow: Login With Refresh Token Test")
        fun `should login and refresh tokens successfully`() {
            val email = AuthFactory.generateEmail()
            val password = "StrongPassword123!"
            registerUser(emailAddress = email, password = password)

            // Authenticate
            val authRequest =
                AuthFactory.createAuthenticationRequest(emailAddress = email, password = password)
            val authResponse = post<String>("/auth/authentication", authRequest, null)
            authResponse.statusCode shouldBe HttpStatus.OK

            val authData = JSONObject(authResponse.body).getJSONObject("data")
            val accessToken = authData.getString("accessToken")
            val refreshToken = authData.getString("refreshToken")
            accessToken shouldNotBe null
            refreshToken shouldNotBe null

            // Use refresh token to get new tokens
            val refreshRequest = AuthFactory.createRefreshTokenRequest(token = refreshToken)
            val refreshResponse = post<String>("/auth/refresh", refreshRequest, null)
            refreshResponse.statusCode shouldBe HttpStatus.OK

            val refreshData = JSONObject(refreshResponse.body).getJSONObject("data")
            val newAccessToken = refreshData.getString("accessToken")
            val newRefreshToken = refreshData.getString("refreshToken")
            newAccessToken shouldNotBe null
            newRefreshToken shouldNotBe null
            newRefreshToken shouldNotBe refreshToken
        }
    }
}


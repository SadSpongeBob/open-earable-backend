package com.openearable.api.auth.interfaces.`in`

import com.openearable.api.auth.application.service.TokenService
import com.openearable.api.auth.interfaces.out.EmailClient
import com.openearable.api.auth.interfaces.out.RefreshTokenRepository
import com.openearable.api.auth.model.entity.RefreshTokenEntity
import com.openearable.api.auth.model.http.SignUpRequest
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.factories.AuthFactory
import com.openearable.api.factories.UserFactory
import com.openearable.api.infrastructure.RestTestClient
import com.openearable.api.user.interfaces.out.UserRepository
import com.openearable.api.user.model.entity.UserEntity
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldNotHaveLength
import io.mockk.coEvery
import io.mockk.impl.annotations.MockK
import java.util.*
import org.json.JSONObject
import org.junit.jupiter.api.ClassOrderer
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestClassOrder
import org.junit.jupiter.api.TestMethodOrder
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus

@TestClassOrder(ClassOrderer.OrderAnnotation::class)
@DisplayName("Auth Module Tester")
class AuthIT(
    @Value("\${auth.jwt.refreshTokenExpiration}") private val refreshTokenExpiration: Long
) : RestTestClient() {
    @Autowired private lateinit var tokenService: TokenService
    @Autowired private lateinit var refreshTokenRepository: RefreshTokenRepository
    @Autowired private lateinit var userRepository: UserRepository
    @Autowired private lateinit var userFactory: UserFactory

    private fun generateToken(
        userId: String,
        tokenExpiration: Date = Date(System.currentTimeMillis() + refreshTokenExpiration),
    ): String {
        return tokenService.generateToken(userId, tokenExpiration)
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(1)
    @DisplayName("Repository Test")
    inner class RepositoryTest {
        @Test
        @Order(1)
        @DisplayName("Refresh Token Save + Load Trip Test")
        fun `refresh token save + load test`() {
            val userId = IdGenerator.generateId("usr")
            val tokenExpiration = Date(System.currentTimeMillis() + refreshTokenExpiration)

            val token = tokenService.generateToken(userId, tokenExpiration)

            refreshTokenRepository.save(
                RefreshTokenEntity(
                    token = token,
                    userId = userId,
                    expiration = refreshTokenExpiration,
                )
            )

            val loaded = refreshTokenRepository.findById(token)

            loaded.isPresent shouldBe true
            loaded.get().token shouldBe token
            loaded.get().userId shouldBe userId
            loaded.get().expiration shouldBe refreshTokenExpiration
        }

        @Test
        @Order(2)
        @DisplayName("Refresh Token TTL Test")
        fun `should set TTL for refresh token`() {
            val userId = IdGenerator.generateId("usr")
            val token = generateToken(userId)
            // 1 second TTL
            val ttlSeconds = 1L

            refreshTokenRepository.save(
                RefreshTokenEntity(token = token, userId = userId, expiration = ttlSeconds)
            )

            Thread.sleep(1500)

            refreshTokenRepository.findById(token).isPresent shouldBe false
        }

        @Test
        @Order(3)
        @DisplayName("Refresh Token Delete Test")
        fun `should delete refresh token test`() {
            val userId = IdGenerator.generateId("usr")
            val token = generateToken(userId)

            refreshTokenRepository.save(RefreshTokenEntity(token, userId, refreshTokenExpiration))

            refreshTokenRepository.deleteById(token)

            refreshTokenRepository.findById(token).isPresent shouldBe false
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(2)
    @DisplayName("Controller Test")
    inner class ControllerTest {
        @MockK private lateinit var emailClient: EmailClient

        private fun JSONObject.validateTokens(): JSONObject {
            val access = this.getString("accessToken")
            val refresh = this.getString("refreshToken")
            access shouldNotHaveLength 0
            refresh shouldNotHaveLength 0
            access shouldNotBe refresh
            access.count { it == '.' } shouldBe 2
            refresh.count { it == '.' } shouldBe 2
            return this
        }

        private fun registerUser(
            userId: String = IdGenerator.generateId("usr"),
            emailAddress: String = AuthFactory.generateEmail(),
            password: String = "StrongPassword123!",
        ): UserEntity {

            return userRepository.save(
                userFactory.createUserEntity(
                    userId = userId,
                    emailAddress = emailAddress,
                    password = password,
                )
            )
        }

        @Test
        @Order(1)
        @DisplayName("Register Successful Test")
        fun `should return 200 when register`() {
            val signUpRequest = AuthFactory.createSignupRequest()

            val response = post<String>("/auth/register", signUpRequest, null)

            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONObject("data").validateTokens()
        }

        @Test
        @Order(2)
        @DisplayName("Register Bad Request Error Test")
        fun `should return 400 when register`() {
            val invalidNameRequest =
                SignUpRequest(
                    name = "12345",
                    emailAddress = AuthFactory.generateEmail(),
                    password = "StrongPassword123!",
                )

            val invalidNameResponse = post<String>("/auth/register", invalidNameRequest, null)
            invalidNameResponse.statusCode shouldBe HttpStatus.BAD_REQUEST

            val invalidEmailRequest =
                SignUpRequest(
                    name = faker.name.firstName(),
                    emailAddress = "badEmAil.example.com",
                    password = "StrongPassword123!",
                )

            val invalidEmailResponse = post<String>("/auth/register", invalidEmailRequest, null)
            invalidEmailResponse.statusCode shouldBe HttpStatus.BAD_REQUEST

            val invalidPasswordRequest =
                SignUpRequest(
                    name = faker.name.firstName(),
                    emailAddress = AuthFactory.generateEmail(),
                    password = "invalid password",
                )

            val invalidPasswordResponse =
                post<String>("/auth/register", invalidPasswordRequest, null)
            invalidPasswordResponse.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(3)
        @DisplayName("Register Conflict Error Test")
        fun `should return 409 when register`() {
            val emailAddress = AuthFactory.generateEmail()
            registerUser(emailAddress = emailAddress)

            val request = AuthFactory.createSignupRequest(emailAddress = emailAddress)
            val response = post<String>("/auth/register", request, null)

            response.statusCode shouldBe HttpStatus.CONFLICT
        }

        @Test
        @Order(4)
        @DisplayName("Authenticate Successful Test")
        fun `should return 200 when authenticate`() {
            val email = AuthFactory.generateEmail()
            val password = "StrongPassword123!"
            registerUser(emailAddress = email, password = password)

            val request =
                AuthFactory.createAuthenticationRequest(emailAddress = email, password = password)

            val response = post<String>("/auth/authentication", request, null)
            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body).getJSONObject("data").validateTokens()
        }

        @Test
        @Order(5)
        @DisplayName("Authenticate Bad Request Error Test")
        fun `should return 400 when authenticate`() {
            val email = ""
            val password = ""

            val blankEmailRequest = AuthFactory.createAuthenticationRequest(emailAddress = email)
            val blankEmailResponse = post<String>("/auth/authentication", blankEmailRequest, null)
            blankEmailResponse.statusCode shouldBe HttpStatus.BAD_REQUEST

            val blankPasswordRequest = AuthFactory.createAuthenticationRequest(password = password)
            val blankPasswordResponse =
                post<String>("/auth/authentication", blankPasswordRequest, null)
            blankPasswordResponse.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(6)
        @DisplayName("Authenticate Unauthorized Error Test")
        fun `should return 401 when authenticate`() {
            val email = AuthFactory.generateEmail()
            registerUser(emailAddress = email)
            val password = "invalidPassword"

            val invalidPasswordRequest =
                AuthFactory.createAuthenticationRequest(emailAddress = email, password = password)
            val invalidPasswordResponse =
                post<String>("/auth/authentication", invalidPasswordRequest, null)
            invalidPasswordResponse.statusCode shouldBe HttpStatus.UNAUTHORIZED

            val invalidEmail = "invalidEmail@example.com"
            val invalidEmailRequest =
                AuthFactory.createAuthenticationRequest(emailAddress = invalidEmail)
            val invalidEmailResponse =
                post<String>("/auth/authentication", invalidEmailRequest, null)
            invalidEmailResponse.statusCode shouldBe HttpStatus.UNAUTHORIZED
        }

        @Test
        @Order(7)
        @DisplayName("Refresh Token Successful Test")
        fun `should return 200 when refresh token`() {
            val userId = IdGenerator.generateId("usr")
            registerUser(userId = userId)

            val token = generateToken(userId = userId)
            val tokenEntity =
                refreshTokenRepository.save(
                    RefreshTokenEntity(
                        token = token,
                        userId = userId,
                        expiration = refreshTokenExpiration,
                    )
                )

            val request = AuthFactory.createRefreshTokenRequest(token = token)
            val response = post<String>("/auth/refresh", request, null)

            response.statusCode shouldBe HttpStatus.OK
            JSONObject(response.body)
                .getJSONObject("data")
                .validateTokens()
                .getString("refreshToken") shouldNotBe tokenEntity.token
        }

        @Test
        @Order(8)
        @DisplayName("Refresh Token Bad Request Error Test")
        fun `should return 400 when refresh token`() {
            val invalidToken = ""

            val request = AuthFactory.createRefreshTokenRequest(token = invalidToken)
            val response = post<String>("/auth/refresh", request, null)

            response.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(9)
        @DisplayName("Refresh Token Expired Error Test")
        fun `should return 401 when refresh token`() {
            val userId = IdGenerator.generateId("usr")
            val token =
                generateToken(
                    userId = userId,
                    tokenExpiration =
                        Date(System.currentTimeMillis().minus(faker.random.nextLong())),
                )

            val request = AuthFactory.createRefreshTokenRequest(token = token)
            val response = post<String>("/auth/refresh", request, null)
            response.statusCode shouldBe HttpStatus.UNAUTHORIZED
        }

        @Test
        @Order(10)
        @DisplayName("Reset Password Successful Test")
        fun `should return 204 when reset password`() {
            coEvery { emailClient.sendEmail(any(), any()) } returns Unit

            val email = AuthFactory.generateEmail()
            registerUser(emailAddress = email)

            val response = delete<String>("/auth/$email/reset-password", email)
            response.statusCode shouldBe HttpStatus.NO_CONTENT
        }

        @Test
        @Order(11)
        @DisplayName("Reset Password Invalid Email Error Test")
        fun `should return 404 when reset password`() {
            val email = AuthFactory.generateEmail()

            val response = delete<String>("/auth/$email/reset-password", email)
            response.statusCode shouldBe HttpStatus.NOT_FOUND
        }

        @Test
        @Order(12)
        @DisplayName("Update User Successful Test")
        fun `should return 204 when update user`() {
            val user = registerUser()

            val request = AuthFactory.createUpdateProfileRequest()

            val response = put<String>("/auth/update", request, userId = user.userId)
            response.statusCode shouldBe HttpStatus.NO_CONTENT

            val updated =
                userRepository.findById(user.userId).orElseThrow {
                    AssertionError("user not found")
                }
            updated.name shouldBe request.name
            updated.emailAddress shouldBe request.emailAddress
        }

        @Test
        @Order(13)
        @DisplayName("Update User Invalid Request Error Test")
        fun `should return 400 when update user`() {
            val blankNameRequest = AuthFactory.createUpdateProfileRequest(name = "12345")
            val blankNameResponse = put<String>("/auth/update", blankNameRequest)

            val invalidEmailRequest =
                AuthFactory.createUpdateProfileRequest(emailAddress = "badEmAil.example.com")
            val invalidEmailResponse = put<String>("/auth/update", invalidEmailRequest)

            val invalidPasswordRequest =
                AuthFactory.createUpdateProfileRequest(password = "bad password")
            val invalidPasswordResponse = put<String>("/auth/update", invalidPasswordRequest)

            blankNameResponse.statusCode shouldBe HttpStatus.BAD_REQUEST
            invalidEmailResponse.statusCode shouldBe HttpStatus.BAD_REQUEST
            invalidPasswordResponse.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        @Test
        @Order(14)
        @DisplayName("Update User Conflict Error Test")
        fun `should return 409 when update user`() {
            val user = registerUser()

            val conflictingEmail = AuthFactory.generateEmail()
            registerUser(emailAddress = conflictingEmail)

            val request = AuthFactory.createUpdateProfileRequest(emailAddress = conflictingEmail)
            val response = put<String>("/auth/update", request, userId = user.userId)
            response.statusCode shouldBe HttpStatus.CONFLICT
        }
    }
}

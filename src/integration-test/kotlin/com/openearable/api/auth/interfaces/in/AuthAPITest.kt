package com.openearable.api.auth.interfaces.`in`

import com.openearable.api.auth.application.service.TokenService
import com.openearable.api.auth.interfaces.out.RefreshTokenRepository
import com.openearable.api.auth.model.entity.RefreshTokenEntity
import com.openearable.api.auth.model.http.SignUpRequest
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.factories.AuthFactory
import com.openearable.api.infrastructure.IntegrationTest
import com.openearable.api.infrastructure.RestTestClient
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldNotHaveLength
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
@DisplayName("Auth Integration Tester")
@IntegrationTest
class AuthTest(
    @Value("\${auth.jwt.refreshTokenExpiration}") private val refreshTokenExpiration: Long
) : RestTestClient() {
    @Autowired private lateinit var tokenService: TokenService

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(1)
    @DisplayName("Repository Test")
    inner class RepositoryTest {
        @Autowired private lateinit var refreshTokenRepository: RefreshTokenRepository

        private fun generateToken(
            userId: String,
            tokenExpiration: Date = Date(System.currentTimeMillis() + refreshTokenExpiration),
        ): String {
            return tokenService.generateToken(userId, tokenExpiration)
        }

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
        private fun JSONObject.validateTokens() {
            val access = this.getString("accessToken")
            val refresh = this.getString("refreshToken")
            access shouldNotHaveLength 0
            refresh shouldNotHaveLength 0
            access shouldNotBe refresh
            access.count { it == '.' } shouldBe 2
            refresh.count { it == '.' } shouldBe 2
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
                    emailAddress = "test.${UUID.randomUUID()}@example.com",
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
                    emailAddress = "test.${UUID.randomUUID()}@example.com",
                    password = "invalid password",
                )

            val invalidPasswordResponse =
                post<String>("/auth/register", invalidPasswordRequest, null)
            invalidPasswordResponse.statusCode shouldBe HttpStatus.BAD_REQUEST
        }
    }
}

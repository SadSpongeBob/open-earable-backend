package com.openearable.api.auth.application.service

import com.openearable.api.auth.interfaces.out.EmailClient
import com.openearable.api.auth.interfaces.out.RefreshTokenRepository
import com.openearable.api.auth.model.http.SignUpRequest
import com.openearable.api.common.BaseServiceTest
import com.openearable.api.common.factory.AuthFactory
import com.openearable.api.common.factory.UserFactory
import com.openearable.api.user.interfaces.out.UserRepository
import com.openearable.api.user.model.entity.UserEntity
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.ClassOrderer
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestClassOrder
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.crypto.password.PasswordEncoder
import java.util.*

@TestClassOrder(ClassOrderer.OrderAnnotation::class)
@DisplayName("AuthenticationService - Register (SignUp) Tests")
class AuthenticationServiceSignUpTest : BaseServiceTest() {
    private val userRepository = mockk<UserRepository>()
    private val passwordEncoder = mockk<PasswordEncoder>()
    private val authManager = mockk<AuthenticationManager>()
    private val userDetailsService = mockk<AuthUserDetailsService>()
    private val tokenService = mockk<TokenService>()
    private val refreshTokenRepository = mockk<RefreshTokenRepository>()
    private val emailClient = mockk<EmailClient>()

    private val authenticationService = AuthenticationService(
        userRepository = userRepository,
        encoder = passwordEncoder,
        authManager = authManager,
        userDetailsService = userDetailsService,
        tokenService = tokenService,
        refreshTokenRepository = refreshTokenRepository,
        accessTokenExpiration = accessTokenExpiration,
        refreshTokenExpiration = refreshTokenExpiration,
        emailClient = emailClient
    )

    private fun setupSuccessfulRegistrationMocks(
        signUpRequest: SignUpRequest,
        encodedPassword: String = "encodedPassword123"
    ): UserEntity {
        val createdUser = UserFactory.createUserEntity(
            name = signUpRequest.name,
            password = encodedPassword,
            emailAddress = signUpRequest.emailAddress
        )

        every { passwordEncoder.encode(signUpRequest.password) } returns encodedPassword
        every { userRepository.findByEmailAddress(signUpRequest.emailAddress.trim().lowercase()) } returns Optional.empty()
        every { userRepository.save(any()) } returns createdUser
        every { tokenService.generateToken(any(), any()) } returns "mock.jwt.token"
        every { refreshTokenRepository.save(any()) } returns mockk()

        return createdUser

    }

    @Test
    @Order(1)
    @DisplayName("Should successfully register")
    fun `should return tokens when register`() {
        val plainPassword = "SecurePassword123!"
        val validName = faker.name.firstName()
        val validEmail = "john.doe@example.com"
        val encodedPassword = "encodedPassword123"

        val signUpRequest = SignUpRequest(
            emailAddress = validEmail,
            password = plainPassword,
            name = validName,
        )

        setupSuccessfulRegistrationMocks(signUpRequest, encodedPassword)

        val result = authenticationService.register(signUpRequest)

        result.isRight() shouldBe true
        val response = result.getOrNull()
        response shouldNotBe null
        response!!.refreshToken.isNotBlank() shouldBe true
        response.accessToken.isNotBlank() shouldBe true

        verify(exactly = 1) { userRepository.findByEmailAddress(validEmail.trim().lowercase()) }
        verify (exactly = 1) { refreshTokenRepository.save(any()) }
        verify (exactly = 1) { passwordEncoder.encode(plainPassword) }
        verify (exactly = 1) { userRepository.save(match { it.password == encodedPassword }) }
    }

    @Test
    @Order(2)
    @DisplayName("Should register successfully with normalization")
    fun `should return tokens when register with normalization`() {
        val originalEmail = "TestUser@Example.COM"
        val normalizedEmail = originalEmail.lowercase().trim()
        val normalizationRequest = AuthFactory.createSignupRequest(emailAddress = originalEmail)

        setupSuccessfulRegistrationMocks(normalizationRequest)

        val normalizationResult = authenticationService.register(normalizationRequest)

        normalizationResult.isRight() shouldBe true
        verify (exactly = 1) { userRepository.findByEmailAddress(normalizedEmail) }
        verify (exactly = 1) { userRepository.save(match { it.emailAddress == normalizedEmail }) }
    }

    @Test
    @Order(3)
    @DisplayName("Should register successfully with trim")
    fun `should return tokens when register with trim`() {
        val emailAddress = "  spaceduser@example.com  "
        val trimmedEmail = emailAddress.trim()
        val trimRequest = AuthFactory.createSignupRequest(emailAddress= emailAddress)

        setupSuccessfulRegistrationMocks(trimRequest)

        val trimResult = authenticationService.register(trimRequest)

        trimResult.isRight() shouldBe true
        verify (exactly = 1) { userRepository.findByEmailAddress(trimmedEmail) }
        verify (exactly = 1) { userRepository.save(match { it.emailAddress == trimmedEmail }) }
    }

    @Test
    @Order(4)
    @DisplayName("Should error when duplicate email")
    fun `should return error when register with duplicate email`() {
        val testEmail = "duplicate@example.com"
        val existingUser = UserFactory.createUserEntity(
            emailAddress = testEmail
        )

        val signUpRequest = AuthFactory.createSignupRequest(emailAddress = testEmail)

        every { userRepository.findByEmailAddress(testEmail.lowercase().trim()) } returns Optional.of(existingUser)

        val result = authenticationService.register(signUpRequest)

        result.isLeft() shouldBe true
    }

    @Test
    @Order(5)
    @DisplayName("Should error when invalid email format")
    fun `should return error when register with invalid email`() {
        val signUpRequest = AuthFactory.createSignupRequest(emailAddress = "invalid-email.format")

        val result = authenticationService.register(signUpRequest)

        result.isLeft() shouldBe true
    }

    @Test
    @Order(6)
    @DisplayName("Should error when weak password")
    fun `should return error when weak password`() {
        val signUpRequest = AuthFactory.createSignupRequest(password = "weak")

        val result = authenticationService.register(signUpRequest)

        result.isLeft() shouldBe true
    }

    @Test
    @Order(7)
    @DisplayName("Should error when empty name")
    fun `should return error when empty name`() {
        val signUpRequest = AuthFactory.createSignupRequest(name = "")

        val result = authenticationService.register(signUpRequest)

        result.isLeft() shouldBe true
    }
}

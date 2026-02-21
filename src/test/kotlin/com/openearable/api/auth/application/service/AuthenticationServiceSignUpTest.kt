package com.openearable.api.auth.application.service

import com.openearable.api.auth.interfaces.out.EmailClient
import com.openearable.api.auth.interfaces.out.RefreshTokenRepository
import com.openearable.api.auth.model.http.SignUpRequest
import com.openearable.api.common.BaseServiceTest
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.user.interfaces.out.UserRepository
import com.openearable.api.user.model.entity.UserEntity
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.crypto.password.PasswordEncoder
import java.util.Optional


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

    private fun getValidFakerName(): String {
        // Generate a valid name that matches the regex: ^[A-Za-z]+(?: [A-Za-z]+)*$
        val firstName = faker.name.firstName().replace(Regex("[^A-Za-z ]"), "")
        val lastName = faker.name.lastName().replace(Regex("[^A-Za-z ]"), "")
        return "$firstName $lastName".trim()
    }

    private fun setupSuccessfulRegistrationMocks(
        signUpRequest: SignUpRequest,
        encodedPassword: String = "encodedPassword123"
    ): UserEntity {
        val createdUser = UserEntity(
            name = signUpRequest.name.trim(),
            emailAddress = signUpRequest.emailAddress.trim().lowercase(),
            password = encodedPassword,
            pictureKey = null
        )

        every { passwordEncoder.encode(signUpRequest.password) } returns encodedPassword
        every { userRepository.findByEmailAddress(signUpRequest.emailAddress.trim().lowercase()) } returns Optional.empty()
        every { userRepository.save(any()) } returns createdUser
        every { tokenService.generateToken(any(), any()) } returns "mock.jwt.token"
        every { refreshTokenRepository.save(any()) } returns mockk()

        return createdUser

    }

    @Test
    @DisplayName("Should successfully register with valid credentials and perform all necessary operations")
    fun `should return tokens when register`() {
        // Test 1: Basic registration with valid credentials
        val plainPassword = "SecurePassword123!"
        val validName = getValidFakerName()
        val validEmail = "john.doe@example.com"
        val encodedPassword = "encodedPassword123"

        val signUpRequest = SignUpRequest(
            emailAddress = validEmail,
            password = plainPassword,
            name = validName,
        )

        setupSuccessfulRegistrationMocks(signUpRequest, encodedPassword)

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert - Basic registration
        result.isRight() shouldBe true
        val response = result.getOrNull()
        response shouldNotBe null
        response!!.accessToken shouldBe "mock.jwt.token"
        response.refreshToken shouldBe "mock.jwt.token"
        response.refreshToken.isNotBlank() shouldBe true
        response.accessToken.isNotBlank() shouldBe true

        // Assert - Both tokens are valid lengths
        (response.accessToken.length > 10) shouldBe true
        (response.refreshToken.length > 10) shouldBe true

        // Verify refresh token repository was called
        verify { refreshTokenRepository.save(any()) }

        // Verify password encoding
        verify { passwordEncoder.encode(plainPassword) }

        // Verify user was saved with encoded password
        verify { userRepository.save(match { it.password == encodedPassword }) }


        // Test 2: Email normalization (lowercase and trim)
        val originalEmail = "TestUser@Example.COM"
        val normalizedEmail = originalEmail.lowercase().trim()
        val normalizationRequest = SignUpRequest(
            emailAddress = originalEmail,
            password = "SecurePassword123!",
            name = getValidFakerName()
        )

        setupSuccessfulRegistrationMocks(normalizationRequest)

        val normalizationResult = authenticationService.register(normalizationRequest)

        normalizationResult.isRight() shouldBe true
        verify { userRepository.findByEmailAddress(normalizedEmail) }
        verify { userRepository.save(match { it.emailAddress == normalizedEmail }) }


        // Test 3: Email whitespace trimming
        val whitespacedEmail = "  spaceduser@example.com  "
        val trimmedEmail = "spaceduser@example.com"
        val trimRequest = SignUpRequest(
            emailAddress = whitespacedEmail,
            password = "SecurePassword123!",
            name = getValidFakerName()
        )

        setupSuccessfulRegistrationMocks(trimRequest)

        val trimResult = authenticationService.register(trimRequest)

        trimResult.isRight() shouldBe true
        verify { userRepository.save(match { it.emailAddress == trimmedEmail }) }
    }

    @Test
    @DisplayName("Should return error when registering with duplicate email")
    fun testRegisterDuplicateEmailError() {
        // Arrange
        val testEmail = "duplicate@example.com"
        val existingUser = UserEntity(
            userId = IdGenerator.generateId("usr"),
            name = getValidFakerName(),
            emailAddress = testEmail.lowercase().trim(),
            password = "hashedPassword",
            pictureKey = null
        )

        val signUpRequest = SignUpRequest(
            emailAddress = testEmail,
            password = "SecurePassword123!",
            name = getValidFakerName()
        )

        // Mock: email already exists
        every { userRepository.findByEmailAddress(testEmail.lowercase().trim()) } returns Optional.of(existingUser)

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isLeft() shouldBe true
        val error = result.leftOrNull()
        error shouldNotBe null
    }

    @Test
    @DisplayName("Should return error when registering with invalid email format")
    fun testRegisterInvalidEmailFormatError() {
        // Arrange - Keep hardcoded invalid emails for edge case testing
        val signUpRequest = SignUpRequest(
            emailAddress = "invalid-email-format",
            password = "SecurePassword123!",
            name = getValidFakerName()
        )

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isLeft() shouldBe true
        val error = result.leftOrNull()
        error shouldNotBe null
    }

    @Test
    @DisplayName("Should return error when registering with weak password")
    fun testRegisterWeakPasswordError() {
        // Arrange
        val signUpRequest = SignUpRequest(
            emailAddress = "weakpass@example.com",
            password = "weak",
            name = getValidFakerName()
        )

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isLeft() shouldBe true
        val error = result.leftOrNull()
        error shouldNotBe null
    }

    @Test
    @DisplayName("Should return error when registering with empty name")
    fun testRegisterEmptyNameError() {
        // Arrange
        val signUpRequest = SignUpRequest(
            emailAddress = "emptyname@example.com",
            password = "SecurePassword123!",
            name = ""
        )

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isLeft() shouldBe true
        val error = result.leftOrNull()
        error shouldNotBe null
    }



    @Test
    @DisplayName("Should be case-insensitive when checking for duplicate emails")
    fun testRegisterCaseInsensitiveDuplicateCheck() {
        // Arrange
        val baseEmail = "testcase@example.com"
        val existingUser = UserEntity(
            userId = IdGenerator.generateId("usr"),
            name = getValidFakerName(),
            emailAddress = baseEmail,
            password = "hashedPassword",
            pictureKey = null
        )

        val signUpRequest = SignUpRequest(
            emailAddress = "TESTCASE@EXAMPLE.COM",
            password = "DifferentPassword123!",
            name = getValidFakerName()
        )

        // Mock: email already exists (case-insensitive)
        every { userRepository.findByEmailAddress(baseEmail) } returns Optional.of(existingUser)

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isLeft() shouldBe true
        val error = result.leftOrNull()
        error shouldNotBe null
    }
}

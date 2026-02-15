package com.openearable.api.auth.application.service

import com.openearable.api.auth.interfaces.out.EmailClient
import com.openearable.api.auth.interfaces.out.RefreshTokenRepository
import com.openearable.api.auth.model.http.SignUpRequest
import com.openearable.api.common.BaseServiceTest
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
import java.util.UUID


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
    @DisplayName("Should return tokens when registering with valid credentials")
    fun `should return tokens when register`() {
        // Arrange
        val fakerName = faker.name.firstName()
        val fakerEmail = faker.internet.email()
        val fakerPassword = "SecurePassword123!"

        val signUpRequest = SignUpRequest(
            emailAddress = fakerEmail,
            password = fakerPassword,
            name = fakerName,
        )

        setupSuccessfulRegistrationMocks(signUpRequest)

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isRight() shouldBe true
        val response = result.getOrNull()
        response shouldNotBe null
        response!!.accessToken shouldBe "mock.jwt.token"
        response.refreshToken shouldBe "mock.jwt.token"
    }

    @Test
    @DisplayName("Should return error when registering with duplicate email")
    fun testRegisterDuplicateEmailError() {
        // Arrange
        val fakerEmail = faker.internet.email()
        val existingUser = UserEntity(
            userId = UUID.randomUUID().toString(),
            name = faker.name.firstName(),
            emailAddress = fakerEmail.lowercase().trim(),
            password = "hashedPassword",
            pictureKey = null
        )

        val signUpRequest = SignUpRequest(
            emailAddress = fakerEmail,
            password = "SecurePassword123!",
            name = faker.name.firstName()
        )

        // Mock: email already exists
        every { userRepository.findByEmailAddress(fakerEmail.lowercase().trim()) } returns Optional.of(existingUser)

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
            name = faker.name.firstName()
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
            emailAddress = faker.internet.email(),
            password = "weak",
            name = faker.name.firstName()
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
            emailAddress = faker.internet.email(),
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
    @DisplayName("Should save refresh token on successful registration")
    fun testRegisterSavesRefreshToken() {
        // Arrange
        val fakerName = faker.name.firstName()
        val fakerEmail = faker.internet.email()
        val fakerPassword = "SecurePassword123!"

        val signUpRequest = SignUpRequest(
            emailAddress = fakerEmail,
            password = fakerPassword,
            name = fakerName
        )

        setupSuccessfulRegistrationMocks(signUpRequest)

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isRight() shouldBe true
        val response = result.getOrNull()
        response?.refreshToken?.isNotBlank() shouldBe true

        // Verify refresh token repository was called
        verify { refreshTokenRepository.save(any()) }
    }

    @Test
    @DisplayName("Should encode password during registration")
    fun testRegisterEncodesPassword() {
        // Arrange
        val plainPassword = "SecurePassword123!"
        val fakerName = faker.name.firstName()
        val fakerEmail = faker.internet.email()
        val encodedPassword = "encodedPassword123"

        val signUpRequest = SignUpRequest(
            emailAddress = fakerEmail,
            password = plainPassword,
            name = fakerName
        )

        setupSuccessfulRegistrationMocks(signUpRequest, encodedPassword)

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isRight() shouldBe true

        // Verify password encoder was called with the plain password
        verify { passwordEncoder.encode(plainPassword) }

        // Verify the user was saved with the encoded password
        verify { userRepository.save(match { it.password == encodedPassword }) }
    }

    @Test
    @DisplayName("Should normalize email (lowercase) during registration")
    fun testRegisterNormalizesEmail() {
        // Arrange
        val fakerName = faker.name.firstName()
        val originalEmail = "TestUser@Example.COM"
        val normalizedEmail = originalEmail.lowercase().trim()

        val signUpRequest = SignUpRequest(
            emailAddress = originalEmail,
            password = "SecurePassword123!",
            name = fakerName
        )

        setupSuccessfulRegistrationMocks(signUpRequest)

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isRight() shouldBe true

        // Verify the repository was checked with the normalized email
        verify { userRepository.findByEmailAddress(normalizedEmail) }

        // Verify the user was saved with the normalized email
        verify { userRepository.save(match { it.emailAddress == normalizedEmail }) }
    }

    @Test
    @DisplayName("Should return both access and refresh tokens on successful signup")
    fun testRegisterReturnsTokens() {
        // Arrange
        val fakerName = faker.name.firstName()
        val fakerEmail = faker.internet.email()

        val signUpRequest = SignUpRequest(
            emailAddress = fakerEmail,
            password = "SecurePassword123!",
            name = fakerName
        )

        setupSuccessfulRegistrationMocks(signUpRequest)

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isRight() shouldBe true
        val response = result.getOrNull()
        response?.accessToken?.isNotBlank() shouldBe true
        response?.refreshToken?.isNotBlank() shouldBe true
        (response?.accessToken!!.length > 10) shouldBe true
        (response.refreshToken.length > 10) shouldBe true
    }

    @Test
    @DisplayName("Should trim whitespace from email during registration")
    fun testRegisterTrimsEmailWhitespace() {
        // Arrange
        val signUpRequest = SignUpRequest(
            emailAddress = "  spaceduser@example.com  ",
            password = "SecurePassword123!",
            name = faker.name.firstName()
        )

        setupSuccessfulRegistrationMocks(signUpRequest)

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isRight() shouldBe true

        // Verify the user was saved with trimmed email
        verify { userRepository.save(match { it.emailAddress == "spaceduser@example.com" }) }
    }

    @Test
    @DisplayName("Should be case-insensitive when checking for duplicate emails")
    fun testRegisterCaseInsensitiveDuplicateCheck() {
        // Arrange
        val baseEmail = "testcase@example.com"
        val existingUser = UserEntity(
            userId = UUID.randomUUID().toString(),
            name = faker.name.firstName(),
            emailAddress = baseEmail,
            password = "hashedPassword",
            pictureKey = null
        )

        val signUpRequest = SignUpRequest(
            emailAddress = "TESTCASE@EXAMPLE.COM",
            password = "DifferentPassword123!",
            name = faker.name.firstName()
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

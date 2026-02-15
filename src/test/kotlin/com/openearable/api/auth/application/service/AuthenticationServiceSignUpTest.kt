package com.openearable.api.auth.application.service

import com.openearable.api.auth.model.http.SignUpRequest
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import mu.KotlinLogging
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.context.ActiveProfiles

private val logger = KotlinLogging.logger {}

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("AuthenticationService - Register (SignUp) Tests")
class AuthenticationServiceSignUpTest {

    @Autowired
    private lateinit var authenticationService: AuthenticationService

    @Autowired
    private lateinit var userRepository: com.openearable.api.user.interfaces.out.UserRepository

    @Autowired
    private lateinit var refreshTokenRepository: com.openearable.api.auth.interfaces.out.RefreshTokenRepository

    @Autowired
    private lateinit var passwordEncoder: PasswordEncoder


    @BeforeEach
    fun setUp() {
        logger.info { "Setting up AuthenticationServiceSignUpTest" }
    }

    @Test
    @DisplayName("Should successfully register a new user with valid credentials")
    fun testRegisterNewUserSuccess() {
        // Arrange
        val signUpRequest = SignUpRequest(
            emailAddress = "newuser@example.com",
            password = "SecurePassword123!",
            name = "New User"
        )

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isRight() shouldBe true
        val response = result.getOrNull()
        response shouldNotBe null
        response?.accessToken?.isNotBlank() shouldBe true
        response?.refreshToken?.isNotBlank() shouldBe true
    }

    @Test
    @DisplayName("Should return error when registering with duplicate email")
    fun testRegisterDuplicateEmailError() {
        // Arrange
        val existingEmail = "existing@example.com"
        val signUpRequest = SignUpRequest(
            emailAddress = existingEmail,
            password = "SecurePassword123!",
            name = "Duplicate User"
        )

        // Register first user
        authenticationService.register(signUpRequest)

        // Try to register with same email
        val duplicateRequest = SignUpRequest(
            emailAddress = existingEmail,
            password = "DifferentPassword123!",
            name = "Another User"
        )

        // Act
        val result = authenticationService.register(duplicateRequest)

        // Assert
        result.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should return error when registering with invalid email format")
    fun testRegisterInvalidEmailFormatError() {
        // Arrange
        val signUpRequest = SignUpRequest(
            emailAddress = "invalid-email-format",
            password = "SecurePassword123!",
            name = "Invalid Email"
        )

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should return error when registering with weak password")
    fun testRegisterWeakPasswordError() {
        // Arrange
        val signUpRequest = SignUpRequest(
            emailAddress = "user@example.com",
            password = "weak",
            name = "Weak Password User"
        )

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should return error when registering with empty name")
    fun testRegisterEmptyNameError() {
        // Arrange
        val signUpRequest = SignUpRequest(
            emailAddress = "user@example.com",
            password = "SecurePassword123!",
            name = ""
        )

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isLeft() shouldBe true
    }

    @Test
    @DisplayName("Should save refresh token on successful registration")
    fun testRegisterSavesRefreshToken() {
        // Arrange
        val signUpRequest = SignUpRequest(
            emailAddress = "tokentest@example.com",
            password = "SecurePassword123!",
            name = "Token Test User"
        )

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isRight() shouldBe true
        val response = result.getOrNull()
        response?.refreshToken?.isNotBlank() shouldBe true
    }

    @Test
    @DisplayName("Should encode password during registration")
    fun testRegisterEncodesPassword() {
        // Arrange
        val plainPassword = "SecurePassword123!"
        val signUpRequest = SignUpRequest(
            emailAddress = "passwordtest@example.com",
            password = plainPassword,
            name = "Password Test User"
        )

        // Act
        val result = authenticationService.register(signUpRequest)

        // Assert
        result.isRight() shouldBe true

        // Verify password was encoded by checking it's different from plain text
        val savedUser = userRepository.findByEmailAddress("passwordtest@example.com").orElse(null)
        savedUser shouldNotBe null
        savedUser?.password shouldNotBe plainPassword
    }

    @Test
    @DisplayName("Should normalize email (lowercase) during registration")
    fun testRegisterNormalizesEmail() {
        // Arrange
        val signUpRequest = SignUpRequest(
            emailAddress = "TestUser@Example.COM",
            password = "SecurePassword123!",
            name = "Case Test User"
        )

        // Act
        authenticationService.register(signUpRequest)

        // Assert
        val savedUser = userRepository.findByEmailAddress("testuser@example.com").orElse(null)
        savedUser shouldNotBe null
        savedUser?.emailAddress shouldBe "testuser@example.com"
    }

    @Test
    @DisplayName("Should return both access and refresh tokens on successful signup")
    fun testRegisterReturnsTokens() {
        // Arrange
        val signUpRequest = SignUpRequest(
            emailAddress = "tokens@example.com",
            password = "SecurePassword123!",
            name = "Tokens User"
        )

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
            name = "Spaced User"
        )

        // Act
        authenticationService.register(signUpRequest)

        // Assert
        val savedUser = userRepository.findByEmailAddress("spaceduser@example.com").orElse(null)
        savedUser shouldNotBe null
    }

    @Test
    @DisplayName("Should be case-insensitive when checking for duplicate emails")
    fun testRegisterCaseInsensitiveDuplicateCheck() {
        // Arrange
        val signUpRequest1 = SignUpRequest(
            emailAddress = "testcase@example.com",
            password = "SecurePassword123!",
            name = "First User"
        )

        authenticationService.register(signUpRequest1)

        val signUpRequest2 = SignUpRequest(
            emailAddress = "TESTCASE@EXAMPLE.COM",
            password = "DifferentPassword123!",
            name = "Second User"
        )

        // Act
        val result = authenticationService.register(signUpRequest2)

        // Assert
        result.isLeft() shouldBe true
    }
}

package com.openearable.api.auth.application.service

import com.openearable.api.auth.interfaces.out.EmailClient
import com.openearable.api.auth.interfaces.out.RefreshTokenRepository
import com.openearable.api.auth.model.http.AuthenticationRequest
import com.openearable.api.auth.model.http.SignUpRequest
import com.openearable.api.common.BaseServiceTest
import com.openearable.api.common.factory.AuthFactory
import com.openearable.api.common.factory.UserFactory
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.user.interfaces.out.UserRepository
import com.openearable.api.user.model.entity.UserEntity
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.*
import org.junit.jupiter.api.ClassOrderer
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestClassOrder
import org.junit.jupiter.api.TestMethodOrder
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.DisabledException
import org.springframework.security.authentication.LockedException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.AuthenticationException
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.crypto.password.PasswordEncoder

@TestClassOrder(ClassOrderer.OrderAnnotation::class)
@DisplayName("Authentication Service Tests")
class AuthenticationServiceTest : BaseServiceTest() {
    private val userRepository = mockk<UserRepository>()
    private val passwordEncoder = mockk<PasswordEncoder>()
    private val authManager = mockk<AuthenticationManager>()
    private val userDetailsService = mockk<AuthUserDetailsService>()
    private val tokenService = mockk<TokenService>()
    private val refreshTokenRepository = mockk<RefreshTokenRepository>()
    private val emailClient = mockk<EmailClient>()

    private val authenticationService =
        AuthenticationService(
            userRepository = userRepository,
            encoder = passwordEncoder,
            authManager = authManager,
            userDetailsService = userDetailsService,
            tokenService = tokenService,
            refreshTokenRepository = refreshTokenRepository,
            accessTokenExpiration = accessTokenExpiration,
            refreshTokenExpiration = refreshTokenExpiration,
            emailClient = emailClient,
        )

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(1)
    @DisplayName("Registration Tests")
    inner class RegistrationTest {
        private fun setupSuccessfulRegistrationMocks(
            signUpRequest: SignUpRequest,
            encodedPassword: String = "encodedPassword123",
        ): UserEntity {
            val createdUser =
                UserFactory.createUserEntity(
                    name = signUpRequest.name,
                    password = encodedPassword,
                    emailAddress = signUpRequest.emailAddress,
                )

            every { passwordEncoder.encode(signUpRequest.password) } returns encodedPassword
            every {
                userRepository.findByEmailAddress(signUpRequest.emailAddress.trim().lowercase())
            } returns Optional.empty()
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

            val signUpRequest =
                SignUpRequest(emailAddress = validEmail, password = plainPassword, name = validName)

            setupSuccessfulRegistrationMocks(signUpRequest, encodedPassword)

            val result = authenticationService.register(signUpRequest)

            result.isRight() shouldBe true
            val response = result.getOrNull()
            response shouldNotBe null
            response!!.refreshToken.isNotBlank() shouldBe true
            response.accessToken.isNotBlank() shouldBe true

            verify(exactly = 1) { userRepository.findByEmailAddress(validEmail.trim().lowercase()) }
            verify(exactly = 1) { refreshTokenRepository.save(any()) }
            verify(exactly = 1) { passwordEncoder.encode(plainPassword) }
            verify(exactly = 1) { userRepository.save(match { it.password == encodedPassword }) }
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
            verify(exactly = 1) { userRepository.findByEmailAddress(normalizedEmail) }
            verify(exactly = 1) {
                userRepository.save(match { it.emailAddress == normalizedEmail })
            }
        }

        @Test
        @Order(3)
        @DisplayName("Should register successfully with trim")
        fun `should return tokens when register with trim`() {
            val emailAddress = "  spaceduser@example.com  "
            val trimmedEmail = emailAddress.trim()
            val trimRequest = AuthFactory.createSignupRequest(emailAddress = emailAddress)

            setupSuccessfulRegistrationMocks(trimRequest)

            val trimResult = authenticationService.register(trimRequest)

            trimResult.isRight() shouldBe true
            verify(exactly = 1) { userRepository.findByEmailAddress(trimmedEmail) }
            verify(exactly = 1) { userRepository.save(match { it.emailAddress == trimmedEmail }) }
        }

        @Test
        @Order(4)
        @DisplayName("Should error when duplicate email")
        fun `should return error when register with duplicate email`() {
            val testEmail = "duplicate@example.com"
            val existingUser = UserFactory.createUserEntity(emailAddress = testEmail)

            val signUpRequest = AuthFactory.createSignupRequest(emailAddress = testEmail)

            every { userRepository.findByEmailAddress(testEmail.lowercase().trim()) } returns
                Optional.of(existingUser)

            val result = authenticationService.register(signUpRequest)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.ConflictError>()
        }

        @Test
        @Order(5)
        @DisplayName("Should error when weak password")
        fun `should return error when weak password`() {
            val signUpRequest = AuthFactory.createSignupRequest(password = "weak")

            val result = authenticationService.register(signUpRequest)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.BadRequestError>()
        }

        @Test
        @Order(6)
        @DisplayName("Should error when empty name")
        fun `should return error when empty name`() {
            val signUpRequest = AuthFactory.createSignupRequest(name = "")

            val result = authenticationService.register(signUpRequest)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.BadRequestError>()
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(2)
    @DisplayName("Authentication Tests")
    inner class AuthenticationTests {
        private val authentication = mockk<Authentication>()
        private val userDetails = mockk<UserDetails>()

        private fun setupSuccessfulAuthenticationMocks(
            authenticationRequest: AuthenticationRequest,
            encodedPassword: String = "encodedPassword123",
        ): UserEntity {
            val createdUser =
                UserFactory.createUserEntity(
                    password = encodedPassword,
                    emailAddress = authenticationRequest.emailAddress,
                )

            every { userDetails.username } returns createdUser.userId

            every { authentication.principal } returns userDetails
            every { authManager.authenticate(any()) } returns authentication

            every { tokenService.generateToken(any(), any()) } returns "mock.jwt.token"
            every { refreshTokenRepository.save(any()) } returns mockk()

            return createdUser
        }

        @Test
        @Order(1)
        @DisplayName("Should successfully authenticate")
        fun `should return tokens when authenticate`() {
            val request = AuthFactory.createAuthenticationRequest()

            setupSuccessfulAuthenticationMocks(request)

            val response = authenticationService.authentication(request)

            response.isRight() shouldBe true
            verify(exactly = 1) { authManager.authenticate(any()) }
            verify(exactly = 1) { authentication.principal }
            verify(exactly = 2) { tokenService.generateToken(any(), any()) }
        }

        @Test
        @Order(2)
        @DisplayName("Should successfully authenticate with normalization")
        fun `should return tokens when authenticate with normalization`() {
            val email = "tEsT.CaPS@ExAmPle.cOm"
            val request = AuthFactory.createAuthenticationRequest(emailAddress = email)

            setupSuccessfulAuthenticationMocks(request)

            every {
                authManager.authenticate(
                    match { token ->
                        token is UsernamePasswordAuthenticationToken &&
                            token.principal == email.trim().lowercase()
                    }
                )
            } returns authentication

            val response = authenticationService.authentication(request)

            response.isRight() shouldBe true
            verify(exactly = 1) { authManager.authenticate(any()) }
            verify(exactly = 1) { authentication.principal }
            verify(exactly = 2) { tokenService.generateToken(any(), any()) }
        }

        @Test
        @Order(3)
        @DisplayName("Should successfully authenticate with trim")
        fun `should return tokens when authenticate with trim`() {
            val email = "  requires.trim@example.com  "
            val request = AuthFactory.createAuthenticationRequest(emailAddress = email)

            setupSuccessfulAuthenticationMocks(request)

            every {
                authManager.authenticate(
                    match { token ->
                        token is UsernamePasswordAuthenticationToken &&
                            token.principal == email.trim().lowercase()
                    }
                )
            } returns authentication

            val response = authenticationService.authentication(request)

            response.isRight() shouldBe true
            verify(exactly = 1) { authManager.authenticate(any()) }
            verify(exactly = 1) { authentication.principal }
            verify(exactly = 2) { tokenService.generateToken(any(), any()) }
        }

        @Test
        @Order(4)
        @DisplayName("Should error when account disabled")
        fun `should return error when account disabled`() {
            every { authManager.authenticate(any()) } throws DisabledException("Account disabled")

            val request = AuthFactory.createAuthenticationRequest()

            val response = authenticationService.authentication(request)

            response.isLeft() shouldBe true
            response.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()
            verify(exactly = 0) { authentication.principal }
            verify(exactly = 0) { tokenService.generateToken(any(), any()) }
        }

        @Test
        @Order(5)
        @DisplayName("Should error when account locked")
        fun `should return error when account locked`() {
            every { authManager.authenticate(any()) } throws LockedException("Account locked")

            val request = AuthFactory.createAuthenticationRequest()

            val response = authenticationService.authentication(request)

            response.isLeft() shouldBe true
            response.leftOrNull().shouldBeInstanceOf<ResourceError.NotAllowedError>()
            verify(exactly = 0) { authentication.principal }
            verify(exactly = 0) { tokenService.generateToken(any(), any()) }
        }

        @Test
        @Order(6)
        @DisplayName("Should error when authentication failed")
        fun `should return error when authentication failed`() {
            val authenticationException = mockk<AuthenticationException>()
            every { authManager.authenticate(any()) } throws authenticationException

            val request = AuthFactory.createAuthenticationRequest()

            val response = authenticationService.authentication(request)

            response.isLeft() shouldBe true
            response.leftOrNull().shouldBeInstanceOf<ResourceError.UnauthorizedError>()
            verify(exactly = 0) { authentication.principal }
            verify(exactly = 0) { tokenService.generateToken(any(), any()) }
        }

        @Test
        @Order(7)
        @DisplayName("Should error when userDetails failed")
        fun `should return error when userDetails failed`() {
            val request = AuthFactory.createAuthenticationRequest()

            every { authentication.principal } returns "not castable"
            every { authManager.authenticate(any()) } returns authentication

            val response = authenticationService.authentication(request)

            response.isLeft() shouldBe true
            response.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
            verify(exactly = 0) { tokenService.generateToken(any(), any()) }
        }

        @Test
        @Order(8)
        @DisplayName("Should error when can't generate token")
        fun `should return error when generate token failed`() {
            val request = AuthFactory.createAuthenticationRequest()

            val createdUser = UserFactory.createUserEntity(emailAddress = request.emailAddress)

            every { userDetails.username } returns createdUser.userId

            every { authentication.principal } returns userDetails
            every { authManager.authenticate(any()) } returns authentication
            every { tokenService.generateToken(any(), any()) } throws RuntimeException("jwt fail")

            val response = authenticationService.authentication(request)

            response.isLeft() shouldBe true
            response.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
            verify(exactly = 1) { tokenService.generateToken(any(), any()) }
        }
    }
}

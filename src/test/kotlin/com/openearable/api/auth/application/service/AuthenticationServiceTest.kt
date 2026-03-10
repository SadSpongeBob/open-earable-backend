package com.openearable.api.auth.application.service

import com.openearable.api.auth.interfaces.out.EmailClient
import com.openearable.api.auth.interfaces.out.RefreshTokenRepository
import com.openearable.api.auth.model.http.AuthenticationRequest
import com.openearable.api.auth.model.http.RefreshTokenRequest
import com.openearable.api.auth.model.http.SignUpRequest
import com.openearable.api.auth.model.http.UpdateProfileRequest
import com.openearable.api.infrastructure.BaseServiceTest
import com.openearable.api.factories.UnitUserFactory
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.factories.AuthFactory
import com.openearable.api.user.interfaces.out.UserRepository
import com.openearable.api.user.model.entity.UserEntity
import io.jsonwebtoken.ExpiredJwtException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.*
import org.junit.jupiter.api.BeforeEach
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
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.core.userdetails.UsernameNotFoundException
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
                UnitUserFactory.createUserEntity(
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
            val existingUser = UnitUserFactory.createUserEntity(emailAddress = testEmail)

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
                UnitUserFactory.createUserEntity(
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

            val createdUser = UnitUserFactory.createUserEntity(emailAddress = request.emailAddress)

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

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(3)
    @DisplayName("Refresh Token Tests")
    inner class RefreshTokenTest {
        private val userDetails = mockk<UserDetails>()

        private fun setupSuccessfulRefreshMocks(refreshTokenRequest: RefreshTokenRequest) {
            val userId = IdGenerator.generateId("usr")
            val tokenEntity =
                AuthFactory.createRefreshToken(
                    refreshToken = refreshTokenRequest.refreshToken,
                    userId = userId,
                )

            every { tokenService.extractUserId(refreshTokenRequest.refreshToken) } returns userId

            every { userDetailsService.loadUserByUserId(userId) } returns userDetails

            every { refreshTokenRepository.findById(refreshTokenRequest.refreshToken) } returns
                Optional.of(tokenEntity)
            every { userDetails.username } returns userId

            every { refreshTokenRepository.delete(tokenEntity) } returns Unit
            every { tokenService.generateToken(any(), any()) } returns "mock.jwt.token"
            every { refreshTokenRepository.save(any()) } returns mockk()
        }

        @Test
        @Order(1)
        @DisplayName("Should successfully refresh token")
        fun `should return token when refresh`() {
            val refreshToken = faker.random.randomString(length = 24)
            val request = AuthFactory.createRefreshTokenRequest(token = refreshToken)

            setupSuccessfulRefreshMocks(refreshTokenRequest = request)

            val response = authenticationService.refreshAccessToken(request)

            response.isRight() shouldBe true
            verify(exactly = 1) { tokenService.extractUserId(refreshToken) }
            verify(exactly = 1) { userDetailsService.loadUserByUserId(any()) }
            verify(exactly = 1) { refreshTokenRepository.findById(refreshToken) }
            verify(exactly = 3) { userDetails.username }
            verify(exactly = 1) { refreshTokenRepository.delete(any()) }
            verify(exactly = 2) { tokenService.generateToken(any(), any()) }
            verify(exactly = 1) { refreshTokenRepository.save(any()) }
        }

        @Test
        @Order(2)
        @DisplayName("Should error when token expired")
        fun `should throw error when token expired`() {
            val request = AuthFactory.createRefreshTokenRequest()

            val exception = mockk<ExpiredJwtException>()
            every { exception.message } returns "Expired token"
            every { tokenService.extractUserId(any()) } throws exception

            val response = authenticationService.refreshAccessToken(request)

            response.isLeft() shouldBe true
            response.leftOrNull().shouldBeInstanceOf<ResourceError.UnauthorizedError>()
            verify(exactly = 0) { userDetailsService.loadUserByUserId(any()) }
            verify(exactly = 0) { refreshTokenRepository.findById(any()) }
            verify(exactly = 0) { userDetails.username }
            verify(exactly = 0) { refreshTokenRepository.delete(any()) }
            verify(exactly = 0) { tokenService.generateToken(any(), any()) }
            verify(exactly = 0) { refreshTokenRepository.save(any()) }
        }

        @Test
        @Order(3)
        @DisplayName("Should error when user not found")
        fun `should throw error when user not found`() {
            val request = AuthFactory.createRefreshTokenRequest()

            setupSuccessfulRefreshMocks(refreshTokenRequest = request)

            every { userDetailsService.loadUserByUserId(any()) } throws
                UsernameNotFoundException("User not found")

            val response = authenticationService.refreshAccessToken(request)

            response.isLeft() shouldBe true
            response.leftOrNull().shouldBeInstanceOf<ResourceError.UnauthorizedError>()
            verify(exactly = 0) { refreshTokenRepository.findById(any()) }
            verify(exactly = 0) { userDetails.username }
            verify(exactly = 0) { refreshTokenRepository.delete(any()) }
            verify(exactly = 0) { tokenService.generateToken(any(), any()) }
            verify(exactly = 0) { refreshTokenRepository.save(any()) }
        }

        @Test
        @Order(4)
        @DisplayName("Should error when token not found")
        fun `should throw error when token not found`() {
            val request = AuthFactory.createRefreshTokenRequest()

            setupSuccessfulRefreshMocks(refreshTokenRequest = request)

            every { refreshTokenRepository.findById(any()) } returns Optional.empty()

            val response = authenticationService.refreshAccessToken(request)

            response.isLeft() shouldBe true
            response.leftOrNull().shouldBeInstanceOf<ResourceError.UnauthorizedError>()
            verify(exactly = 0) { userDetails.username }
            verify(exactly = 0) { refreshTokenRepository.delete(any()) }
            verify(exactly = 0) { tokenService.generateToken(any(), any()) }
            verify(exactly = 0) { refreshTokenRepository.save(any()) }
        }

        @Test
        @Order(5)
        @DisplayName("Should error when token doesn't belong to user")
        fun `should throw error when token doesn't belong to user`() {
            val request = AuthFactory.createRefreshTokenRequest()

            val tokenOwner = IdGenerator.generateId("usr")
            val tokenEntity =
                AuthFactory.createRefreshToken(
                    refreshToken = request.refreshToken,
                    userId = tokenOwner
                )

            val userId = IdGenerator.generateId("usr")

            every { tokenService.extractUserId(request.refreshToken) } returns userId

            every { userDetailsService.loadUserByUserId(userId) } returns userDetails

            every { refreshTokenRepository.findById(request.refreshToken) } returns
                Optional.of(tokenEntity)
            every { userDetails.username } returns userId

            val result = authenticationService.refreshAccessToken(request)
            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.UnauthorizedError>()
            verify(exactly = 0) { refreshTokenRepository.delete(any()) }
            verify(exactly = 0) { tokenService.generateToken(any(), any()) }
            verify(exactly = 0) { refreshTokenRepository.save(any()) }
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(4)
    @DisplayName("Reset Password Tests")
    inner class ResetPasswordTest {
        private val userDetails = mockk<UserDetails>()

        @BeforeEach
        fun setupSuccessfulResetMocks() {
            val userId = IdGenerator.generateId("usr")
            every { userDetailsService.loadUserByUsername(any()) } returns userDetails
            every { userDetails.username } returns userId

            every { tokenService.generateToken(any(), any()) } returns "mock.jwt.token"
            every { emailClient.sendEmail(any(), any()) } returns Unit
        }

        @Test
        @Order(1)
        @DisplayName("Should reset password successfully")
        fun `should send email when reset password`() {
            val emailAddress = AuthFactory.generateEmail()

            val response = authenticationService.resetPassword(emailAddress)
            response.isRight() shouldBe true
            verify(exactly = 1) { userDetailsService.loadUserByUsername(emailAddress) }
            verify(exactly = 1) { userDetails.username }
            verify(exactly = 1) { tokenService.generateToken(any(), any()) }
            verify(exactly = 1) { emailClient.sendEmail(emailAddress, any()) }
        }

        @Test
        @Order(2)
        @DisplayName("Should error when user not found")
        fun `should throw error when user not found`() {
            val emailAddress = AuthFactory.generateEmail()

            every { userDetailsService.loadUserByUsername(any()) } throws
                UsernameNotFoundException("User not found")

            val response = authenticationService.resetPassword(emailAddress)
            response.isLeft() shouldBe true
            response.leftOrNull().shouldBeInstanceOf<ResourceError.NotFoundError>()
            verify(exactly = 0) { userDetails.username }
            verify(exactly = 0) { tokenService.generateToken(any(), any()) }
            verify(exactly = 0) { emailClient.sendEmail(any(), any()) }
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(5)
    @DisplayName("Update User Tests")
    inner class UpdateUserTest {
        private fun setupSuccessfulUpdateMocks(request: UpdateProfileRequest, userId: String) {
            val encodedPassword = "encodedPassword123!"
            val user = UnitUserFactory.createUserEntity(userId = userId)
            every { passwordEncoder.encode(request.password) } returns encodedPassword
            every { userRepository.findById(userId) } returns Optional.of(user)
            every {
                userRepository.findByEmailAddress(request.emailAddress.trim().lowercase())
            } returns Optional.empty()
            every { userRepository.save(any()) } returns mockk()
        }

        @Test
        @Order(1)
        @DisplayName("Should successfully update user")
        fun `should successfully update user`() {
            val request = AuthFactory.createUpdateProfileRequest()
            val userId = IdGenerator.generateId("usr")

            setupSuccessfulUpdateMocks(request, userId)

            val response = authenticationService.updateUser(request, userId)
            response.isRight() shouldBe true
            verify(exactly = 1) { userRepository.findById(userId) }
            verify(exactly = 1) { userRepository.findByEmailAddress(request.emailAddress) }
            verify(exactly = 1) { passwordEncoder.encode(any()) }
            verify(exactly = 1) { userRepository.save(any()) }
        }

        @Test
        @Order(2)
        @DisplayName("Should successfully update user with normalization")
        fun `should successfully update user with normalization`() {
            val email = "CaPs.tEsT@EXamPlE.cOm"
            val request = AuthFactory.createUpdateProfileRequest(emailAddress = email)
            val userId = IdGenerator.generateId("usr")

            setupSuccessfulUpdateMocks(request, userId)

            val response = authenticationService.updateUser(request, userId)
            response.isRight() shouldBe true
            val normalized = email.lowercase().trim()
            verify(exactly = 1) { userRepository.findByEmailAddress(normalized) }
        }

        @Test
        @Order(3)
        @DisplayName("Should successfully update user with trim")
        fun `should successfully update user with trim`() {
            val email = "  requires.trim@example.com  "
            val request = AuthFactory.createUpdateProfileRequest(emailAddress = email)
            val userId = IdGenerator.generateId("usr")

            setupSuccessfulUpdateMocks(request, userId)

            val response = authenticationService.updateUser(request, userId)
            response.isRight() shouldBe true
            val normalized = email.lowercase().trim()
            verify(exactly = 1) { userRepository.findByEmailAddress(normalized) }
        }

        @Test
        @Order(4)
        @DisplayName("Should not update password")
        fun `should not update password`() {
            val email = AuthFactory.generateEmail()
            val request =
                AuthFactory.createUpdateProfileRequest(emailAddress = email, password = null)
            val userId = IdGenerator.generateId("usr")

            setupSuccessfulUpdateMocks(request, userId)

            val response = authenticationService.updateUser(request, userId)
            response.isRight() shouldBe true
            verify(exactly = 0) { passwordEncoder.encode(any()) }
        }

        @Test
        @Order(5)
        @DisplayName("Should successfully update user when email not changed")
        fun `should successfully update user when email not changed`() {
            val email = AuthFactory.generateEmail()
            val userId = IdGenerator.generateId("usr")
            val existingUser = UnitUserFactory.createUserEntity(userId = userId, emailAddress = email)

            every { passwordEncoder.encode(any()) } returns "encodedPassword!"
            every { userRepository.findById(userId) } returns Optional.of(existingUser)
            every { userRepository.findByEmailAddress(email.lowercase().trim()) } returns
                Optional.of(existingUser)
            every { userRepository.save(any()) } returns mockk()

            val request = AuthFactory.createUpdateProfileRequest(emailAddress = email)

            val result = authenticationService.updateUser(request, userId)
            result.isRight() shouldBe true
            verify(exactly = 1) { userRepository.findById(userId) }
            verify(exactly = 1) { userRepository.findByEmailAddress(email) }
        }

        @Test
        @Order(6)
        @DisplayName("Should error when user not found")
        fun `should return error when user not found`() {
            val request = AuthFactory.createUpdateProfileRequest()
            val userId = IdGenerator.generateId("usr")

            every { userRepository.findById(userId) } returns Optional.empty()

            val response = authenticationService.updateUser(request, userId)
            response.isLeft() shouldBe true
            response.leftOrNull().shouldBeInstanceOf<ResourceError.InternalError>()
            verify(exactly = 0) { userRepository.findByEmailAddress(request.emailAddress) }
            verify(exactly = 0) { passwordEncoder.encode(any()) }
            verify(exactly = 0) { userRepository.save(any()) }
        }

        @Test
        @Order(7)
        @DisplayName("Should error when duplicate email")
        fun `should return error when register with duplicate email`() {
            val testEmail = "duplicate@example.com"
            val existingUser = UnitUserFactory.createUserEntity(emailAddress = testEmail)

            val userId = IdGenerator.generateId("usr")
            val request = AuthFactory.createUpdateProfileRequest(emailAddress = testEmail)

            every { userRepository.findById(userId) } returns Optional.of(mockk())
            every { userRepository.findByEmailAddress(testEmail.lowercase().trim()) } returns
                Optional.of(existingUser)

            val result = authenticationService.updateUser(request, userId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.ConflictError>()
            verify(exactly = 0) { passwordEncoder.encode(any()) }
            verify(exactly = 0) { userRepository.save(any()) }
        }

        @Test
        @Order(8)
        @DisplayName("Should error when weak password")
        fun `should return error when weak password`() {
            val userId = IdGenerator.generateId("usr")
            val request = AuthFactory.createUpdateProfileRequest(password = "weak")

            val result = authenticationService.updateUser(request, userId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.BadRequestError>()
        }

        @Test
        @Order(9)
        @DisplayName("Should error when empty name")
        fun `should return error when empty name`() {
            val userId = IdGenerator.generateId("usr")
            val request = AuthFactory.createUpdateProfileRequest(name = "")

            val result = authenticationService.updateUser(request, userId)

            result.isLeft() shouldBe true
            result.leftOrNull().shouldBeInstanceOf<ResourceError.BadRequestError>()
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(6)
    @DisplayName("Extract UserId Tests")
    inner class ExtractUserIdTests {
        private val authentication = mockk<Authentication>()
        private val user = mockk<User>()

        private fun setupSuccessfulExtractMocks(userId: String) {
            every { authentication.principal } returns user
            every { user.username } returns userId
        }

        @Test
        @Order(1)
        @DisplayName("Should successfully extract userId")
        fun `should return userId when extract userId`() {
            val userId = IdGenerator.generateId("usr")

            setupSuccessfulExtractMocks(userId = userId)

            val result = authenticationService.extractUserIdFromAuth(authentication)

            result shouldBe userId
            verify(exactly = 1) { authentication.principal }
            verify(exactly = 1) { user.username }
        }

        @Test
        @Order(2)
        @DisplayName("Should error when principal is not a User")
        fun `should throw ClassCastException when principal is not User`() {
            every { authentication.principal } returns "not-a-user"

            shouldThrow<ClassCastException> {
                authenticationService.extractUserIdFromAuth(authentication)
            }
        }

        @Test
        @Order(3)
        @DisplayName("Should error when principal is null")
        fun `should throw when principal is null`() {
            every { authentication.principal } returns null

            shouldThrow<NullPointerException> {
                authenticationService.extractUserIdFromAuth(authentication)
            }
        }
    }
}

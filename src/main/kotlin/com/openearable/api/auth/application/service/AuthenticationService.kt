package com.openearable.api.auth.application.service

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.right
import com.openearable.api.auth.interfaces.out.EmailClient
import com.openearable.api.auth.interfaces.out.RefreshTokenRepository
import com.openearable.api.auth.model.entity.RefreshTokenEntity
import com.openearable.api.auth.model.http.AuthenticationRequest
import com.openearable.api.auth.model.http.AuthenticationResponse
import com.openearable.api.auth.model.http.RefreshTokenRequest
import com.openearable.api.auth.model.http.SignUpRequest
import com.openearable.api.auth.model.http.UpdateProfileRequest
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.user.interfaces.out.UserRepository
import com.openearable.api.user.model.mapper.UserMapper
import io.jsonwebtoken.ExpiredJwtException
import java.util.*
import java.util.concurrent.TimeUnit
import mu.KotlinLogging
import org.springframework.beans.factory.annotation.Value
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.DisabledException
import org.springframework.security.authentication.LockedException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

private val logger = KotlinLogging.logger {}

@Service
class AuthenticationService(
    private val userRepository: UserRepository,
    private val encoder: PasswordEncoder,
    private val authManager: AuthenticationManager,
    private val userDetailsService: AuthUserDetailsService,
    private val tokenService: TokenService,
    private val refreshTokenRepository: RefreshTokenRepository,
    @Value("\${auth.jwt.accessTokenExpiration}") private val accessTokenExpiration: Long,
    @Value("\${auth.jwt.refreshTokenExpiration}") private val refreshTokenExpiration: Long,
    private val emailClient: EmailClient,
) {
    /**
     * Registers the user and returns the access and refresh tokens.
     *
     * @see SignUpRequest
     * @author SadSpongeBob
     */
    @Transactional
    fun register(signUpRequest: SignUpRequest): Either<ResourceError, AuthenticationResponse> {
        return Either.catch {
                if (!signUpRequest.isValid().first) {
                    return signUpRequest.isValid().second?.let {
                        ResourceError.BadRequestError(it).left()
                    } ?: ResourceError.BadRequestError().left()
                }
                val email = signUpRequest.emailAddress
                val userOptional = userRepository.findByEmailAddress(email)

                return when (userOptional.isPresent) {
                    false -> {
                        val user =
                            userRepository.save(
                                UserMapper.mapSignupRequestToUser(signUpRequest, encoder)
                            )

                        val userDetails =
                            User.builder()
                                .username(user.userId)
                                .password(user.password)
                                .authorities(emptyList())
                                .build()

                        val accessToken = createAccessToken(userDetails)
                        val refreshToken = createRefreshToken(userDetails)

                        AuthenticationResponse(accessToken, refreshToken).right()
                    }
                    true -> {
                        ResourceError.ConflictError(
                                email,
                                "The Email",
                                message =
                                    "The Email: $email is already registered to a different account",
                            )
                            .left()
                    }
                }
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
    }

    /**
     * Authenticates the user by returning the access and refresh tokens.
     *
     * @see AuthenticationRequest
     * @author SadSpongeBob
     */
    @Transactional
    fun authentication(
        authenticationRequest: AuthenticationRequest
    ): Either<ResourceError, AuthenticationResponse> {
        return Either.catch {
                val authentication =
                    try {
                        authManager.authenticate(
                            UsernamePasswordAuthenticationToken(
                                authenticationRequest.emailAddress.lowercase(),
                                authenticationRequest.password,
                            )
                        )
                    } catch (ex: DisabledException) {
                        return ResourceError.NotAllowedError().left()
                    } catch (ex: LockedException) {
                        return ResourceError.NotAllowedError().left()
                    } catch (ex: BadCredentialsException) {
                        return ResourceError.UnauthorizedError().left()
                    }

                val user = authentication.principal as UserDetails

                val accessToken = createAccessToken(user)
                val refreshToken = createRefreshToken(user)

                AuthenticationResponse(accessToken = accessToken, refreshToken = refreshToken)
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError(it.message ?: "Authentication Error") }
    }

    /**
     * Refreshes the access token. Invalidates the old refresh token and replaces it with new one.
     *
     * @see RefreshTokenRequest
     * @author SadSpongebob
     */
    @Transactional
    fun refreshAccessToken(
        refreshTokenRequest: RefreshTokenRequest
    ): Either<ResourceError, AuthenticationResponse> {
        return Either.catch {
                val userId =
                    try {
                        tokenService.extractUserId(refreshTokenRequest.refreshToken)
                    } catch (ex: ExpiredJwtException) {
                        return ResourceError.UnauthorizedError(ex.message ?: "Expired token").left()
                    }

                userId.let { user ->
                    val currentUserDetails = userDetailsService.loadUserByUserId(user)
                    val refreshTokenOptional =
                        refreshTokenRepository.findById(refreshTokenRequest.refreshToken)

                    return when (refreshTokenOptional.isPresent) {
                        true -> {
                            val refreshToken = refreshTokenOptional.get()
                            when (currentUserDetails.username == refreshToken.userId) {
                                true -> {
                                    refreshTokenRepository.delete(refreshToken)
                                    val newAccessToken = createAccessToken(currentUserDetails)
                                    val newRefreshToken = createRefreshToken(currentUserDetails)
                                    AuthenticationResponse(
                                            accessToken = newAccessToken,
                                            refreshToken = newRefreshToken,
                                        )
                                        .right()
                                }
                                false -> {
                                    ResourceError.UnauthorizedError().left()
                                }
                            }
                        }
                        false -> {
                            ResourceError.UnauthorizedError().left()
                        }
                    }
                }
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
    }

    /**
     * Sends a reset password link to the email address.
     *
     * @author SadSpongeBob
     */
    fun resetPassword(emailAddress: String): Either<ResourceError, Unit> {
        return Either.catch {
            val user = userDetailsService.loadUserByUsername(emailAddress)
            val authToken = createAccessToken(user)
            emailClient.sendEmail(emailAddress, authToken)
            Unit.right()
        }.mapLeft { ex ->
            when (ex) {
                is UsernameNotFoundException -> ResourceError.NotFoundError(emailAddress, "User with email address")
                else -> {
                    logger.error { "An unexpected error occurred: ${ex.message}, and the stackTrace is: ${ex.stackTraceToString()}" }
                    ResourceError.InternalError()
                }
            }
        }.flatMap { it }
    }

    /**
     * Updates the authenticated user's profile (name, email, password).
     *
     * @see UpdateProfileRequest
     * @author mayasjain
     */
    @Transactional
    fun updateProfile(
        request: UpdateProfileRequest,
        authentication: Authentication
    ): Either<ResourceError, Unit> {
        return Either.catch {

                if (!request.isValid().first) {
                    return request.isValid().second?.let {
                        ResourceError.BadRequestError(it).left()
                    } ?: ResourceError.BadRequestError().left()
                }

                val userId = extractUserIdFromAuth(authentication)

                val userOptional = userRepository.findById(userId)
                return when (userOptional.isPresent) {
                    false -> {
                        ResourceError.NotFoundError(userId, "User").left()
                    }
                    true -> {
                        val currentUser = userOptional.get()

                        if (request.emailAddress != null) {
                            val normalizedEmail = request.emailAddress.trim().lowercase()
                            val existingUserOptional = userRepository.findByEmailAddress(normalizedEmail)

                            if (existingUserOptional.isPresent && existingUserOptional.get().userId != userId) {
                                return ResourceError.ConflictError(
                                    normalizedEmail,
                                    "The Email",
                                    message = "The Email: $normalizedEmail is already registered to a different account"
                                ).left()
                            }
                        }

                        val updatedUser = currentUser.copy(
                            name = request.name?.trim() ?: currentUser.name,
                            emailAddress = request.emailAddress?.trim()?.lowercase() ?: currentUser.emailAddress,
                            password = request.password?.let { encoder.encode(it.trim()) } ?: currentUser.password
                        )

                        userRepository.save(updatedUser)
                        Unit.right()
                    }
                }
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
    }

    fun extractUserIdFromAuth(authentication: Authentication): String {
        val user = authentication.principal as User
        return user.username
    }

    private fun createAccessToken(user: UserDetails): String {
        return tokenService.generateToken(
            subject = user.username,
            expiration = Date(System.currentTimeMillis() + accessTokenExpiration),
        )
    }

    private fun createRefreshToken(user: UserDetails): String {
        val userId = user.username
        val token =
            tokenService.generateToken(
                subject = userId,
                expiration = Date(System.currentTimeMillis() + refreshTokenExpiration),
            )
        val expirationSeconds = TimeUnit.MILLISECONDS.toSeconds(refreshTokenExpiration)

        val tokenEntity =
            RefreshTokenEntity(token = token, userId = userId, expiration = expirationSeconds)
        refreshTokenRepository.save(tokenEntity)
        return token
    }
}

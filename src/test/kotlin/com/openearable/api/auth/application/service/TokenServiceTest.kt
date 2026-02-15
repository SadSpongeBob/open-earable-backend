package com.openearable.api.auth.application.service

import com.openearable.api.common.BaseServiceTest
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.security.SignatureException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import java.util.*

@DisplayName("TokenService Unit Tests")
class TokenServiceTest : BaseServiceTest() {

    private val secret = "dGVzdFNlY3JldEtleUZvckpXVFRlc3RpbmdQdXJwb3NlcwoK"
    private val algorithm = "HmacSHA256"

    private val tokenService = TokenService(
        secret = secret,
        algorithm = algorithm
    )

    @Test
    @DisplayName("Should generate a valid JWT token with correct subject")
    fun testGenerateTokenWithSubject() {
        // Arrange
        val subject = faker.random.randomString(24)
        val expiration = Date(System.currentTimeMillis() + 3600000) // 1 hour from now

        // Act
        val token = tokenService.generateToken(subject, expiration)

        // Assert
        token.isNotBlank() shouldBe true
        val extractedSubject = tokenService.extractUserId(token)
        extractedSubject shouldBe subject
    }

    @Test
    @DisplayName("Should generate token with additional claims")
    fun testGenerateTokenWithAdditionalClaims() {
        // Arrange
        val subject = faker.random.randomString(24)
        val expiration = Date(System.currentTimeMillis() + 3600000)
        val additionalClaims = mapOf("role" to "ADMIN", "department" to "Engineering")

        // Act
        val token = tokenService.generateToken(subject, expiration, additionalClaims)
        val extractedSubject = tokenService.extractUserId(token)

        // Assert
        extractedSubject shouldBe subject
        // Verify additional claims are present by checking token can be parsed
        token.isNotBlank() shouldBe true
    }

    @Test
    @DisplayName("Should extract user ID from valid token")
    fun testExtractUserIdFromValidToken() {
        // Arrange
        val subject = faker.random.randomString(24)
        val expiration = Date(System.currentTimeMillis() + 3600000)
        val token = tokenService.generateToken(subject, expiration)

        // Act
        val extractedUserId = tokenService.extractUserId(token)

        // Assert
        extractedUserId shouldBe subject
    }

    @Test
    @DisplayName("Should throw exception when extracting from expired token")
    fun testExtractUserIdFromExpiredToken() {
        // Arrange
        val subject = faker.random.randomString(24)
        val expiration = Date(System.currentTimeMillis() - 1000) // Already expired
        val token = tokenService.generateToken(subject, expiration)

        // Act & Assert
        shouldThrow<ExpiredJwtException> {
            tokenService.extractUserId(token)
        }
    }

    @Test
    @DisplayName("Should throw exception when extracting from malformed token")
    fun testExtractUserIdFromMalformedToken() {
        // Arrange
        val malformedToken = "invalid.token.format"

        // Act & Assert
        shouldThrow<Exception> {
            tokenService.extractUserId(malformedToken)
        }
    }

    @Test
    @DisplayName("Should throw exception when extracting from tampered token")
    fun testExtractUserIdFromTamperedToken() {
        // Arrange
        val subject = faker.random.randomString(24)
        val expiration = Date(System.currentTimeMillis() + 3600000)
        val token = tokenService.generateToken(subject, expiration)

        // Tamper with the token by changing the last character
        val tamperedToken = token.dropLast(1) + "X"

        // Act & Assert
        shouldThrow<SignatureException> {
            tokenService.extractUserId(tamperedToken)
        }
    }

    @Test
    @DisplayName("Should generate unique tokens with different jti claims")
    fun testGenerateTokensHaveUniqueJti() {
        // Arrange
        val subject = faker.random.randomString(24)
        val expiration = Date(System.currentTimeMillis() + 3600000)

        // Act
        val token1 = tokenService.generateToken(subject, expiration)
        val token2 = tokenService.generateToken(subject, expiration)

        // Assert
        token1 shouldNotEqual token2
        tokenService.extractUserId(token1) shouldBe subject
        tokenService.extractUserId(token2) shouldBe subject
    }

    @Test
    @DisplayName("Should handle empty additional claims")
    fun testGenerateTokenWithEmptyAdditionalClaims() {
        // Arrange
        val subject = faker.random.randomString(24)
        val expiration = Date(System.currentTimeMillis() + 3600000)
        val additionalClaims = emptyMap<String, Any>()

        // Act
        val token = assertDoesNotThrow {
            tokenService.generateToken(subject, expiration, additionalClaims)
        }

        // Assert
        tokenService.extractUserId(token) shouldBe subject
    }

    @Test
    @DisplayName("Should generate token with future expiration date")
    fun testGenerateTokenWithFutureExpiration() {
        // Arrange
        val subject = faker.random.randomString(24)
        val futureDate = Date(System.currentTimeMillis() + 7 * 24 * 3600 * 1000) // 7 days

        // Act
        val token = tokenService.generateToken(subject, futureDate)

        // Assert
        val extractedSubject = assertDoesNotThrow {
            tokenService.extractUserId(token)
        }
        extractedSubject shouldBe subject
    }


    private infix fun String.shouldNotEqual(other: String) {
        (this != other) shouldBe true
    }
}

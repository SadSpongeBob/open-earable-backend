package com.openearable.api.auth.application.service

import com.openearable.api.infrastructure.BaseServiceTest
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.security.SignatureException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldNotBeEqual
import io.kotest.matchers.shouldBe
import java.util.*
import org.junit.jupiter.api.ClassOrderer
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestClassOrder
import org.junit.jupiter.api.assertDoesNotThrow

@TestClassOrder(ClassOrderer.OrderAnnotation::class)
@DisplayName("TokenService Unit Tests")
class TokenServiceTest : BaseServiceTest() {
    private val tokenService = TokenService(secret = tokenSecret, algorithm = tokenAlgorithm)

    private fun tokenExpiration(milliseconds: Long = refreshTokenExpiration): Date {
        return Date(System.currentTimeMillis() + milliseconds)
    }

    @Test
    @Order(1)
    @DisplayName("Token generation with subject test")
    fun `should generate valid token with subject`() {
        val subject = faker.random.randomString(24)
        val expiration = tokenExpiration()

        val token = tokenService.generateToken(subject, expiration)

        token.isNotBlank() shouldBe true
        val extractedSubject = tokenService.extractUserId(token)
        extractedSubject shouldBe subject
    }

    @Test
    @Order(2)
    @DisplayName("Token generation with additional claims test")
    fun `should generate valid token with additional claims`() {
        val subject = faker.random.randomString(24)
        val expiration = tokenExpiration()
        val additionalClaims = mapOf("role" to "ADMIN", "department" to "ENGINEERING")

        val token = tokenService.generateToken(subject, expiration, additionalClaims)

        token.isNotBlank() shouldBe true
        val extractedSubject = tokenService.extractUserId(token)
        extractedSubject shouldBe subject
    }

    @Test
    @Order(3)
    @DisplayName("Expired token error test")
    fun `should throw when expired token`() {
        val subject = faker.random.randomString(24)
        val expiration = tokenExpiration(-1000)
        val token = tokenService.generateToken(subject, expiration)

        shouldThrow<ExpiredJwtException> { tokenService.extractUserId(token) }
    }

    @Test
    @Order(4)
    @DisplayName("Malformed token error test")
    fun `should throw when extracting malformed token`() {
        val malformedToken = "invalid.token.format"

        shouldThrow<Exception> { tokenService.extractUserId(malformedToken) }
    }

    @Test
    @Order(5)
    @DisplayName("Tampered token error test")
    fun `should throw when extracting tampered token`() {
        val subject = faker.random.randomString(24)
        val expiration = tokenExpiration()
        val token = tokenService.generateToken(subject, expiration)

        val tamperedToken = token.dropLast(3) + "XXX"

        shouldThrow<SignatureException> { tokenService.extractUserId(tamperedToken) }
    }

    @Test
    @Order(6)
    @DisplayName("Unique token generation test")
    fun `should generate unique tokens with different jti claims`() {
        val subject = faker.random.randomString(24)
        val expiration = tokenExpiration()

        val token1 = tokenService.generateToken(subject, expiration)
        val token2 = tokenService.generateToken(subject, expiration)

        token1 shouldNotBeEqual token2
        tokenService.extractUserId(token1) shouldBe subject
        tokenService.extractUserId(token2) shouldBe subject
    }

    @Test
    @Order(7)
    @DisplayName("Token generation with empty claims test")
    fun `should generate valid token with empty claims`() {
        val subject = faker.random.randomString(24)
        val expiration = tokenExpiration()
        val additionalClaims = emptyMap<String, Any>()

        val token = assertDoesNotThrow {
            tokenService.generateToken(subject, expiration, additionalClaims)
        }

        tokenService.extractUserId(token) shouldBe subject
    }
}

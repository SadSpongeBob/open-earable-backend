package com.openearable.api.infrastructure

import com.openearable.api.auth.application.service.TokenService
import io.github.serpro69.kfaker.faker
import java.util.*
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.ResponseEntity

/**
 * Wraps around the [AbstractIntegrationTest] class, adding functionality for endpoint calls.
 * - Wraps endpoint calls.
 * - Gets or generates auth tokens for the headers.
 * - Adds headers to the calls, passing in `userId`.
 * - Allows user mocking and or switching between users during tests.
 *
 * @see AbstractIntegrationTest
 * @author SadSpongeBob
 */
abstract class RestTestClient : AbstractIntegrationTest() {
    protected val faker = faker {}

    @Autowired private lateinit var tokenService: TokenService

    @Autowired lateinit var restTemplate: TestRestTemplate

    @Value("\${auth.jwt.accessTokenExpiration}") private lateinit var accessTokenExpiration: String

    private val tokenCache = mutableMapOf<String, String>()

    final inline fun <reified U> get(
        url: String,
        userId: String? = "usr_1234",
    ): ResponseEntity<U> =
        restTemplate.exchange(
            "/api/$url",
            HttpMethod.GET,
            HttpEntity<Any>(setHeaders(userId)),
            U::class.java,
        )

    final inline fun <reified U> post(
        url: String,
        body: Any?,
        userId: String? = "usr_1234",
    ): ResponseEntity<U> =
        restTemplate.exchange(
            "/api/$url",
            HttpMethod.POST,
            HttpEntity(body, setHeaders(userId)),
            U::class.java,
        )

    final inline fun <reified U> put(
        url: String,
        body: Any?,
        userId: String? = "usr_1234",
    ): ResponseEntity<U> =
        restTemplate.exchange(
            "/api/$url",
            HttpMethod.PUT,
            HttpEntity(body, setHeaders(userId)),
            U::class.java,
        )

    final inline fun <reified U> delete(
        url: String,
        userId: String? = "usr_1234",
    ): ResponseEntity<U> =
        restTemplate.exchange(
            "/api/$url",
            HttpMethod.DELETE,
            HttpEntity<Any>(setHeaders(userId)),
            U::class.java,
        )

    /**
     * Sets the headers for calls using the passed in [userId] for the call.
     *
     * If there isn't any available token for that [userId] already, it generates a new one and
     * passes that one in.
     *
     * If [userId] is `null` it doesn't add the authorization header at all.
     *
     * @author SadSpongeBob
     */
    fun setHeaders(userId: String?): HttpHeaders {
        val headers = HttpHeaders()
        headers.set("Content-Type", "application/json")

        if (userId == null) {
            return headers
        }

        val token =
            tokenCache.getOrPut(userId) {
                tokenService.generateToken(
                    subject = userId,
                    expiration = Date(System.currentTimeMillis() + accessTokenExpiration.toLong()),
                )
            }

        headers.set("Authorization", "Bearer $token")
        return headers
    }

    /**
     * Clears the token cache to prevent stale tokens from being reused in subsequent tests.
     * Should be called after each test to ensure test isolation.
     *
     * @author SadSpongeBob
     */
    internal fun clearTokenCache() {
        tokenCache.clear()
    }
}

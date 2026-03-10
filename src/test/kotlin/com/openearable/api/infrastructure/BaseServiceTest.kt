package com.openearable.api.infrastructure

import io.github.serpro69.kfaker.Faker
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import mu.KotlinLogging
import org.junit.jupiter.api.DisplayName

private val logger = KotlinLogging.logger {}

/**
 * Base class to be used in service tests. Provides common configuration values and methods.
 *
 * @author mayasjain
 */
@DisplayName("Service Unit Tests")
abstract class BaseServiceTest {
    protected val accessTokenExpiration = 86400000L
    protected val refreshTokenExpiration = 86400000L
    protected val faker = Faker()
    protected val tokenSecret = "dGVzdFNlY3JldEtleUZvckpXVFRlc3RpbmdQdXJwb3NlcwoK"
    protected val tokenAlgorithm = "HmacSHA256"
    protected val secret = "dGVzdFNlY3JldEtleUZvckpXVFRlc3RpbmdQdXJwb3NlcwoK"
    protected val algorithm = "HmacSHA256"

    /** Assert that a value is not null */
    protected fun <T> assertNotNull(value: T?, message: String = "Value should not be null") {
        value shouldNotBe null
    }

    /** Assert that a value is null */
    protected fun <T> assertNull(value: T?, message: String = "Value should be null") {
        value shouldBe null
    }

    /** Assert that two values are equal */
    protected fun <T> assertEqual(actual: T, expected: T, message: String = "") {
        actual shouldBe expected
    }

    /** Assert that two values are not equal */
    protected fun <T> assertNotEqual(actual: T, expected: T, message: String = "") {
        actual shouldNotBe expected
    }

    /** Assert that a string contains a substring */
    protected fun assertStringContains(actual: String, substring: String) {
        actual.contains(substring) shouldBe true
    }

    /** Log info message in test */
    protected fun logInfo(message: String) {
        logger.info { message }
    }

    /** Log error message in test */
    protected fun logError(message: String) {
        logger.error { message }
    }
}

package com.openearable.api.common

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import mu.KotlinLogging
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName

private val logger = KotlinLogging.logger {}

/**
 * Base class for all service unit tests.
 * Provides common setup, logging, and assertion utilities.
 *
 * Usage:
 * ```
 * class MyServiceTest : BaseServiceTest() {
 *     private lateinit var myService: MyService
 *
 *     @BeforeEach
 *     override fun setUp() {
 *         super.setUp()
 *         myService = MyService(mockRepository)
 *     }
 * }
 * ```
 */
@DisplayName("Service Unit Tests")
@Suppress("unused")
abstract class BaseServiceTest {

    @BeforeEach
    open fun setUp() {
        logger.info { "Setting up test: ${this::class.simpleName}" }
    }

    /**
     * Assert that a value is not null
     */
    @Suppress("unused")
    protected fun <T> assertNotNull(value: T?, message: String = "Value should not be null") {
        value shouldNotBe null
    }

    /**
     * Assert that a value is null
     */
    @Suppress("unused")
    protected fun <T> assertNull(value: T?, message: String = "Value should be null") {
        value shouldBe null
    }

    /**
     * Assert that two values are equal
     */
    @Suppress("unused")
    protected fun <T> assertEqual(actual: T, expected: T, message: String = "") {
        actual shouldBe expected
    }

    /**
     * Assert that two values are not equal
     */
    @Suppress("unused")
    protected fun <T> assertNotEqual(actual: T, expected: T, message: String = "") {
        actual shouldNotBe expected
    }

    /**
     * Assert that a string contains a substring
     */
    @Suppress("unused")
    protected fun assertStringContains(actual: String, substring: String) {
        actual.contains(substring) shouldBe true
    }

    /**
     * Log info message in test
     */
    @Suppress("unused")
    protected fun logInfo(message: String) {
        logger.info { message }
    }

    /**
     * Log error message in test
     */
    @Suppress("unused")
    protected fun logError(message: String) {
        logger.error { message }
    }
}

package com.openearable.api.infrastructure

import com.openearable.api.common.model.error.ResourceError
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlin.math.abs

/**
 * Common assertion utilities for tests.
 * Provides convenient assertion methods beyond standard Kotest assertions.
 *
 * Usage:
 * ```
 * val user = testUser
 * assertUserNotNull(user)
 * assertEmailValid(user.emailAddress)
 * ```
 */
@Suppress("unused")
object TestDataAssertions {

    /**
     * Assert that an email address is valid
     */
    @Suppress("unused")
    fun assertEmailValid(email: String) {
        email shouldContain "@"
        email.split("@").size shouldBe 2
        email.split("@")[0].isNotBlank() shouldBe true
        email.split("@")[1].isNotBlank() shouldBe true
    }

    /**
     * Assert that a string is a valid UUID format (approximately)
     */
    @Suppress("unused")
    fun assertValidId(id: String) {
        id.isNotBlank() shouldBe true
        id.length shouldBe 24 // MongoDB ObjectId length
    }

    /**
     * Assert that a timestamp is recent (within last 5 minutes)
     */
    @Suppress("unused")
    fun assertRecentTimestamp(timestamp: Long) {
        val now = System.currentTimeMillis()
        val difference = abs(now - timestamp)
        difference shouldBe (difference <= 300000) // 5 minutes
    }

    /**
     * Assert that a ResourceError is of a specific type
     */
    @Suppress("unused")
    fun assertErrorType(error: ResourceError, expectedType: Class<out ResourceError>) {
        error::class.java shouldBe expectedType
    }

    /**
     * Assert that a list is not empty
     */
    @Suppress("unused")
    fun <T> assertListNotEmpty(list: List<T>) {
        list.isEmpty() shouldBe false
    }

    /**
     * Assert that a list is empty
     */
    @Suppress("unused")
    fun <T> assertListEmpty(list: List<T>) {
        list.isEmpty() shouldBe true
    }

    /**
     * Assert that a list has a specific size
     */
    @Suppress("unused")
    fun <T> assertListSize(list: List<T>, expectedSize: Int) {
        list.size shouldBe expectedSize
    }

    /**
     * Assert that a map contains a specific key
     */
    @Suppress("unused")
    fun <K, V> assertMapContainsKey(map: Map<K, V>, key: K) {
        map.containsKey(key) shouldBe true
    }

    /**
     * Assert that a value is within a range
     */
    @Suppress("unused")
    fun assertInRange(value: Long, min: Long, max: Long) {
        value shouldBe (value in min..max)
    }

    /**
     * Assert that an exception of a specific type is thrown
     */
    @Suppress("unused")
    inline fun <reified T : Throwable> assertThrowsException(crossinline block: () -> Unit) {
        shouldThrow<T> { block() }
    }
}


package com.openearable.api.common

import arrow.core.Either
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.shouldBe

/**
 * Custom Kotest matchers for Arrow Either type.
 * Simplifies assertions on Either<ResourceError, T> types.
 *
 * Usage:
 * ```
 * val result: Either<ResourceError, String> = Right("success")
 * result should beRight()
 * result.getOrNull() shouldBe "success"
 *
 * val errorResult: Either<ResourceError, String> = Left(ResourceError.NotFoundError("123", "User"))
 * errorResult should beLeft()
 * ```
 */

/**
 * Matcher that asserts Either is Right
 */
@Suppress("unused")
fun <L, R> beRight(): Matcher<Either<L, R>> {
    return object : Matcher<Either<L, R>> {
        override fun test(value: Either<L, R>): MatcherResult {
            return MatcherResult(
                value.isRight(),
                { "Expected Either to be Right but was ${value::class.simpleName}" },
                { "Expected Either to not be Right" }
            )
        }
    }
}

/**
 * Matcher that asserts Either is Left
 */
@Suppress("unused")
fun <L, R> beLeft(): Matcher<Either<L, R>> {
    return object : Matcher<Either<L, R>> {
        override fun test(value: Either<L, R>): MatcherResult {
            return MatcherResult(
                value.isLeft(),
                { "Expected Either to be Left but was Right" },
                { "Expected Either to not be Left" }
            )
        }
    }
}

/**
 * Extension property to safely get right value from Either
 */
fun <L, R> Either<L, R>.getOrThrow(): R {
    return this.fold(
        { throw IllegalStateException("Expected Either to be Right but was Left: $it") },
        { it }
    )
}

/**
 * Extension property to safely get left value from Either
 */
fun <L, R> Either<L, R>.getLeftOrThrow(): L {
    return this.fold({ it }, { throw IllegalStateException("Expected Either to be Left but was Right") })
}

/**
 * Assert Either contains a specific right value
 */
@Suppress("unused")
infix fun <L, R> Either<L, R>.shouldContainRight(expected: R) {
    if (!this.isRight()) throw AssertionError("Expected Either to be Right but was Left")
    this.getOrThrow() shouldBe expected
}

/**
 * Assert Either contains a specific left error
 */
@Suppress("unused")
infix fun <L, R> Either<L, R>.shouldContainLeft(expected: L) {
    if (!this.isLeft()) throw AssertionError("Expected Either to be Left but was Right")
    this.getLeftOrThrow() shouldBe expected
}

/**
 * Assert Either is Right and apply predicate
 */
@Suppress("unused")
fun <L, R> Either<L, R>.shouldBeRightWith(predicate: (R) -> Boolean) {
    if (!this.isRight()) throw AssertionError("Expected Either to be Right but was Left")
    val value = this.getOrThrow()
    if (!predicate(value)) throw AssertionError("Right value did not match predicate")
}

/**
 * Assert Either is Left and apply predicate
 */
@Suppress("unused")
fun <L, R> Either<L, R>.shouldBeLeftWith(predicate: (L) -> Boolean) {
    if (!this.isLeft()) throw AssertionError("Expected Either to be Left but was Right")
    val value = this.getLeftOrThrow()
    if (!predicate(value)) throw AssertionError("Left value did not match predicate")
}



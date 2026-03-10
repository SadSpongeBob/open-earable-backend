package com.openearable.api.infrastructure

import arrow.core.Either
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult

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


package com.openearable.api.auth.application.service

import com.openearable.api.infrastructure.BaseServiceTest
import com.openearable.api.factories.UnitUserFactory
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.factories.AuthFactory
import com.openearable.api.user.interfaces.out.UserRepository
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.*
import org.junit.jupiter.api.ClassOrderer
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestClassOrder
import org.junit.jupiter.api.TestMethodOrder
import org.springframework.security.core.userdetails.UsernameNotFoundException

@TestClassOrder(ClassOrderer.OrderAnnotation::class)
@DisplayName("Authentication Service Tests")
class AuthUserDetailsServiceTest : BaseServiceTest() {
    private val userRepository = mockk<UserRepository>()

    private val authUserDetailsService = AuthUserDetailsService(userRepository)

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(1)
    @DisplayName("Load By Username Test")
    inner class LoadByUsernameTest {
        @Test
        @Order(1)
        @DisplayName("Should successfully load by username")
        fun `should return user details when load by username`() {
            val email = AuthFactory.generateEmail()

            val user = UnitUserFactory.createUserEntity(emailAddress = email)

            every { userRepository.findByEmailAddress(email) } returns Optional.of(user)

            val result = authUserDetailsService.loadUserByUsername(email)
            result.username shouldBe user.userId
            result.password shouldBe user.password
            verify(exactly = 1) { userRepository.findByEmailAddress(email) }
        }

        @Test
        @Order(2)
        @DisplayName("Should error when user not found")
        fun `should throw error when user not found`() {
            val email = AuthFactory.generateEmail()

            every { userRepository.findByEmailAddress(email) } returns Optional.empty()

            shouldThrow<UsernameNotFoundException> {
                authUserDetailsService.loadUserByUsername(email)
            }
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(2)
    @DisplayName("Load By User Id Test")
    inner class LoadByUserIdTest {
        @Test
        @Order(1)
        @DisplayName("Should successfully load by userId")
        fun `should return user details when load by userId`() {
            val userId = IdGenerator.generateId("usr")

            val user = UnitUserFactory.createUserEntity(userId = userId)

            every { userRepository.findById(userId) } returns Optional.of(user)

            val result = authUserDetailsService.loadUserByUserId(userId)
            result.username shouldBe user.userId
            result.password shouldBe user.password
            verify(exactly = 1) { userRepository.findById(userId) }
        }

        @Test
        @Order(2)
        @DisplayName("Should error when user not found")
        fun `should throw error when user not found`() {
            val userId = IdGenerator.generateId("usr")

            every { userRepository.findById(userId) } returns Optional.empty()

            shouldThrow<UsernameNotFoundException> {
                authUserDetailsService.loadUserByUserId(userId)
            }
        }
    }
}

package com.openearable.api.infrastructure

import com.openearable.api.auth.application.service.AuthUserDetailsService
import io.mockk.every
import io.mockk.mockk
import mu.KotlinLogging
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.security.core.userdetails.User

private val logger = KotlinLogging.logger {}

/**
 * Mocks the [AuthUserDetailsService] bean.
 *
 * @see AuthUserDetailsService
 * @author SadSpongeBob
 */
@TestConfiguration
class MockSecurityConfig {

    /**
     * Mocks the current authentication, allowing to pass in `userId` to the tests.
     *
     * @author SadSpongeBob
     */
    @Bean
    @Primary
    fun authUserDetailsService(): AuthUserDetailsService =
        mockk<AuthUserDetailsService> {
            every { loadUserByUserId(any()) } answers
                {
                    val userId = firstArg<String>()
                    logger.info { "Mocking authentication for user with userId: $userId" }
                    User.builder().username(userId).password("").authorities(emptyList()).build()
                }
        }
}

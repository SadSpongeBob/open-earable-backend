package com.openearable.api.common

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.context.SecurityContext
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetails

/**
 * Utility functions for testing Spring Security related code.
 * Provides helpers to set up security context and create mock authentication objects.
 *
 * Usage:
 * ```
 * // Set authenticated user in security context
 * val userId = "test-user-123"
 * setAuthenticationForTest(userId)
 *
 * // Later in test, clear the context
 * clearSecurityContext()
 * ```
 */
@Suppress("unused")
object TestSecurityUtils {

    /**
     * Create a UserDetails object for testing
     */
    @Suppress("unused")
    fun createTestUserDetails(
        username: String = TestConstants.TEST_USER_ID,
        password: String = TestConstants.TEST_USER_PASSWORD,
        authorities: Collection<GrantedAuthority> = emptyList(),
    ): UserDetails {
        return User.builder()
            .username(username)
            .password(password)
            .authorities(authorities)
            .accountExpired(false)
            .accountLocked(false)
            .credentialsExpired(false)
            .disabled(false)
            .build()
    }

    /**
     * Create an Authentication token for testing
     */
    fun createTestAuthenticationToken(
        principal: String = TestConstants.TEST_USER_ID,
        credentials: String = TestConstants.TEST_USER_PASSWORD,
        authorities: Collection<GrantedAuthority> = emptyList(),
    ): Authentication {
        return UsernamePasswordAuthenticationToken(principal, credentials, authorities)
    }

    /**
     * Set an authenticated user in the security context
     */
    @Suppress("unused")
    fun setAuthenticationForTest(
        userId: String = TestConstants.TEST_USER_ID,
        authorities: Collection<GrantedAuthority> = emptyList(),
    ) {
        val authentication = createTestAuthenticationToken(userId, authorities = authorities)
        val context: SecurityContext = SecurityContextHolder.createEmptyContext()
        context.authentication = authentication
        SecurityContextHolder.setContext(context)
    }

    /**
     * Clear the security context after test
     */
    @Suppress("unused")
    fun clearSecurityContext() {
        SecurityContextHolder.clearContext()
    }

    /**
     * Get the currently authenticated user ID from security context
     */
    @Suppress("unused")
    fun getCurrentAuthenticatedUserId(): String? {
        return SecurityContextHolder.getContext().authentication?.name
    }

    /**
     * Check if a user is authenticated in the current context
     */
    @Suppress("unused")
    fun isAuthenticated(): Boolean {
        return SecurityContextHolder.getContext().authentication?.isAuthenticated == true
    }
}



package com.openearable.api.auth.infrastructure.security

import com.openearable.api.auth.application.service.AuthUserDetailsService
import org.springframework.security.authentication.AuthenticationProvider
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component

@Component
class PrincipalAuthenticationProvider(
    private val userDetailsService: AuthUserDetailsService,
    private val passwordEncoder: PasswordEncoder
) : AuthenticationProvider {

    /**
     * Validates user credentials against stored user details.
     *
     * @param authentication Token with principal (email) and credentials (password)
     * @return Authenticated token with user details
     * @throws BadCredentialsException if password invalid
     * @author SadSpongebob
     */
    override fun authenticate(authentication: Authentication): Authentication {
        val principal = authentication.principal as String
        val password = authentication.credentials as String

        val userDetails = userDetailsService.loadUserByUsername(principal)

        if (!passwordEncoder.matches(password, userDetails.password)) {
            throw BadCredentialsException("Invalid credentials")
        }

        return UsernamePasswordAuthenticationToken(userDetails, null, userDetails.authorities)
    }

    override fun supports(authentication: Class<*>): Boolean {
        return UsernamePasswordAuthenticationToken::class.java.isAssignableFrom(authentication)
    }
}
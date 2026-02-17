package com.openearable.api.auth.infrastructure.security

import com.openearable.api.auth.application.service.AuthUserDetailsService
import com.openearable.api.auth.application.service.TokenService
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import kotlin.jvm.Throws

@Component
class AuthorizationFilter(
    private val userDetailsService: AuthUserDetailsService,
    private val tokenService: TokenService,
) : OncePerRequestFilter() {
    /**
     * Extracts JWT from Authorization header and populates SecurityContext with user details.
     *
     * @param request HTTP request
     * @param response HTTP response
     * @param filterChain Filter chain
     * @throws Exception if processing fails
     * @author SadSpongebob
     */
    @Throws(Exception::class)
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val authorizationHeader: String? = request.getHeader("Authorization")
        if (null != authorizationHeader && authorizationHeader.startsWith("Bearer ")) {
            val token: String = authorizationHeader.substringAfter("Bearer ")
            val userId: String = tokenService.extractUserId(token)

            if (SecurityContextHolder.getContext().authentication == null) {
                val userDetails: UserDetails = userDetailsService.loadUserByUserId(userId)

                if (userId == userDetails.username) {
                    val authToken =
                        UsernamePasswordAuthenticationToken(
                            userDetails,
                            null,
                            userDetails.authorities,
                        )
                    authToken.details = WebAuthenticationDetailsSource().buildDetails(request)
                    SecurityContextHolder.getContext().authentication = authToken
                }
            }
        }

        filterChain.doFilter(request, response)
    }
}
package com.openearable.api.auth.infrastructure.security

import com.openearable.api.auth.application.service.AuthUserDetailsService
import com.openearable.api.user.interfaces.out.UserRepository
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.ProviderManager
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.DefaultSecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource

@Configuration
class SecurityConfiguration(
    @Value("\${auth.exclude.patterns}") private val excludePatterns: List<String>,
    @Value("\${auth.cors.urls}") private val corsUrls: List<String>,
    @Value("\${auth.cors.allowed-methods}") private val corsMethods: List<String>,
    @Qualifier("delegatedAuthenticationEntryPoint")
    private val authEntryPoint: DelegatedAuthenticationEntryPoint,
) {
    @Bean
    fun userDetailsService(userRepository: UserRepository): AuthUserDetailsService =
        AuthUserDetailsService(userRepository)

    @Bean
    fun authenticationManager(
        principalAuthenticationProvider: PrincipalAuthenticationProvider
    ): AuthenticationManager {
        return ProviderManager(listOf(principalAuthenticationProvider))
    }

    @Bean
    fun corsConfigurationSource(): CorsConfigurationSource {
        val config = CorsConfiguration()
        config.allowedOrigins = corsUrls
        config.allowedMethods = corsMethods
        config.allowedHeaders = listOf("*")
        config.allowCredentials = false

        val source = UrlBasedCorsConfigurationSource()
        source.registerCorsConfiguration("/**", config)
        return source
    }

    /**
     * Configures security filter chain with JWT authentication, CORS, and authorization rules.
     *
     * @param http HttpSecurity to configure
     * @param exceptionHandlingFilter Handles JWT/auth exceptions
     * @param jwtAuthenticationFilter Extracts and validates JWT tokens
     * @param principalAuthenticationProvider Validates credentials
     * @return Configured DefaultSecurityFilterChain
     * @author SadSpongebob
     */
    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        exceptionHandlingFilter: ExceptionHandlingFilter,
        jwtAuthenticationFilter: AuthorizationFilter,
        principalAuthenticationProvider: PrincipalAuthenticationProvider,
    ): DefaultSecurityFilterChain {
        http
            .cors {}
            .authenticationProvider(principalAuthenticationProvider)
            .csrf { it.disable() }
            .authorizeHttpRequests {
                it.requestMatchers(*excludePatterns.toTypedArray())
                    .permitAll()
                    .anyRequest()
                    .authenticated()
            }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .addFilterBefore(
                exceptionHandlingFilter,
                UsernamePasswordAuthenticationFilter::class.java,
            )
            .addFilterBefore(
                jwtAuthenticationFilter,
                UsernamePasswordAuthenticationFilter::class.java,
            )
            .exceptionHandling { exceptionHandlingCustomizer ->
                exceptionHandlingCustomizer.authenticationEntryPoint(authEntryPoint)
            }

        return http.build()
    }

    @Bean
    fun encoder(): PasswordEncoder = BCryptPasswordEncoder()
}
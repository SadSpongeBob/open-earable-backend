package com.openearable.api.auth.infrastructure.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.common.model.http.RestResponse
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.MalformedJwtException
import io.jsonwebtoken.UnsupportedJwtException
import io.jsonwebtoken.security.SecurityException
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import mu.KotlinLogging
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

private val kLogger = KotlinLogging.logger {}

@Component
class ExceptionHandlingFilter(private val objectMapper: ObjectMapper) : OncePerRequestFilter() {
    /**
     * Handles JWT and authentication exceptions, converting them to error responses.
     *
     * @param request HTTP request
     * @param response HTTP response
     * @param filterChain Filter chain
     * @author SadSpongebob
     */
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        try {
            filterChain.doFilter(request, response)
        } catch (ex: UnsupportedJwtException) {
            kLogger.warn { "Unsupported JWT: ${ex.message}" }
            writeJsonError(response, ResourceError.UnauthorizedError("Unsupported token"))
        } catch (ex: ExpiredJwtException) {
            kLogger.warn { "Expired JWT: ${ex.message}" }
            writeJsonError(response, ResourceError.UnauthorizedError("Token expired"))
        } catch (ex: SecurityException) {
            kLogger.warn { "Invalid JWT signature: ${ex.message}" }
            writeJsonError(response, ResourceError.UnauthorizedError("Invalid JWT signature"))
        } catch (ex: MalformedJwtException) {
            kLogger.warn { "Malformed JWT: ${ex.message}" }
            writeJsonError(response, ResourceError.UnauthorizedError("Malformed JWT token"))
        } catch (ex: AccessDeniedException) {
            kLogger.warn { "Access denied: ${ex.message}" }
            writeJsonError(response, ResourceError.NotAllowedError())
        } catch (ex: JwtException) {
            kLogger.warn { "Unexpected JWT exception: ${ex.message}" }
            writeJsonError(response, ResourceError.UnauthorizedError("Invalid token"))
        } catch (ex: Exception) {
            kLogger.error {
                "An unexpected error occurred: ${ex.message}, and the stackTrace is: ${ex.stackTraceToString()}"
            }
            writeJsonError(
                response,
                ResourceError.InternalError(ex.message ?: "An internal server error occurred"),
            )
        }
    }

    private fun writeJsonError(response: HttpServletResponse, resourceError: ResourceError) {
        if (response.isCommitted) return

        val restResponse = RestResponse.ko(resourceError)
        response.status = restResponse.status.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.writer.write(objectMapper.writeValueAsString(restResponse.body))
    }
}
package com.openearable.api.common.infrastructure.errors

import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.common.model.http.RestResponse
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.security.SignatureException
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.DisabledException
import org.springframework.security.core.AuthenticationException
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.validation.FieldError
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
class ControllerAdvice {
    /**
     * Handles authentication and authorization-related exceptions.
     *
     * @param ex Authentication exception
     * @return UnauthorizedError response
     * @author SadSpongebob
     */
    @ExceptionHandler(
        value =
            [
                ExpiredJwtException::class,
                AuthenticationException::class,
                SignatureException::class,
                BadCredentialsException::class,
                UsernameNotFoundException::class,
            ]
    )
    fun handleAuthenticationExceptions(ex: Exception): RestResponse {
        return RestResponse.ko(
            ex.message?.let { ResourceError.UnauthorizedError(it) }
                ?: ResourceError.UnauthorizedError()
        )
    }

    /**
     * Handles access denied and disabled user exceptions.
     *
     * @param ex Access/disabled exception
     * @return NotAllowedError response
     * @author SadSpongebob
     */
    @ExceptionHandler(value = [AccessDeniedException::class, DisabledException::class])
    fun handleAccessDenied(ex: Exception): RestResponse {
        return RestResponse.ko(ResourceError.NotAllowedError())
    }

    /**
     * Handles validation errors, extracting field-level error details.
     *
     * @param ex Validation exception
     * @return BadRequestError with detailed field errors
     * @author SadSpongebob
     */
    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidationException(ex: MethodArgumentNotValidException): RestResponse {
        val errors =
            ex.bindingResult.allErrors.map { error ->
                val field = if (error is FieldError) error.field else error.objectName
                val rejectedValue = if (error is FieldError) error.rejectedValue else "invalid value"
                if (error.defaultMessage != null) {
                    ResourceError.BadRequestError("In $field: ${error.defaultMessage}")
                } else {
                    ResourceError.BadRequestError(
                        "Field ($field) has invalid value: $rejectedValue"
                    )
                }
            }

        return RestResponse.ko(ResourceError.BadRequestError(list = errors))
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun handleMethodNotSupported(ex: HttpRequestMethodNotSupportedException): RestResponse {
        return RestResponse.ko(ResourceError.BadRequestError("Method ${ex.method} not allowed"))
    }

    @ExceptionHandler(value = [Exception::class])
    fun handleGenericException(ex: Exception): RestResponse {
        return RestResponse.ko(
            ex.message?.let { ResourceError.InternalError(it) } ?: ResourceError.InternalError()
        )
    }
}

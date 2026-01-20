package com.openearable.api.common.model.http

import com.openearable.api.common.model.error.ResourceError
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity

sealed class RestResponse(body: Any, open val status: HttpStatus) :
    ResponseEntity<Any>(body, status) {
    companion object {
        fun ok(data: Any) = SuccessfulResponse(HttpResponseWrapper(data), HttpStatus.OK)

        fun created(data: Any) = SuccessfulResponse(HttpResponseWrapper(data), HttpStatus.CREATED)

        fun ko(error: ResourceError): ErrorResponse =
            ErrorResponse(
                HttpErrorWrapper(error.message, error.list.map { it.message }),
                error.resolveHttpErrorResponse(error),
            )

        fun noContent(data: Any) =
            SuccessfulResponse(HttpResponseWrapper(data), HttpStatus.NO_CONTENT)
    }

    class ErrorResponse(error: HttpErrorWrapper, override val status: HttpStatus) :
        RestResponse(body = error, status = status)

    class SuccessfulResponse<T>(data: HttpResponseWrapper<T>, override val status: HttpStatus) :
        RestResponse(body = data, status = status)
}

data class HttpResponseWrapper<T>(val data: T)

data class HttpErrorWrapper(val message: String, val errors: List<String> = emptyList())

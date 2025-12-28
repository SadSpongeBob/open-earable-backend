package com.openearable.api.common.model.error

import org.springframework.http.HttpStatus

interface Error {
    fun resolveHttpErrorResponse(error: Error): HttpStatus =
        when (error) {
            is ResourceError.BadRequestError -> HttpStatus.BAD_REQUEST
            is ResourceError.NotAllowedError -> HttpStatus.FORBIDDEN
            is ResourceError.UnauthorizedError -> HttpStatus.UNAUTHORIZED
            is ResourceError.NotFoundError -> HttpStatus.NOT_FOUND
            is ResourceError.ConflictError -> HttpStatus.CONFLICT
            is ResourceError.InternalError -> HttpStatus.INTERNAL_SERVER_ERROR
            is ResourceError.TimeoutError -> HttpStatus.GATEWAY_TIMEOUT
            else -> HttpStatus.INTERNAL_SERVER_ERROR
        }
}

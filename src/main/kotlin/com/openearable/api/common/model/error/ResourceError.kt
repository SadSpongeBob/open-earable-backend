package com.openearable.api.common.model.error

sealed interface ResourceError : Error {
    val message: String
    val list: List<ResourceError>

    class BadRequestError(
        override val message: String = "Bad request",
        override val list: List<ResourceError> = emptyList()
    ) : ResourceError

    class NotAllowedError(
        override val message: String = "User doesn't have the access to this resource",
        override val list: List<ResourceError> = emptyList()
    ) : ResourceError

    class UnauthorizedError(
        override val message: String = "User is not authorized",
        override val list: List<ResourceError> = emptyList()
    ) : ResourceError

    class NotFoundError(
        private val id: String,
        private val resourceName: String,
        override val message: String = "$resourceName: $id not found",
        override val list: List<ResourceError> = emptyList()
    ) : ResourceError

    class ConflictError(
        private val id: String,
        private val resourceName: String,
        private val base: String = "in database",
        override val message: String = "$resourceName: $id already exists $base",
        override val list: List<ResourceError> = emptyList()
    ) : ResourceError

    class InternalError(
        override val message: String = "An internal server error occurred",
        override val list: List<ResourceError> = emptyList()
    ) : ResourceError

    class TimeoutError(
        override val message: String = "Server timed out",
        override val list: List<ResourceError> = emptyList()
    ) : ResourceError
}

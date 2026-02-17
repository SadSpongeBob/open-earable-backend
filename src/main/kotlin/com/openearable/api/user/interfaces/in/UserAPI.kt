package com.openearable.api.user.interfaces.`in`

import com.openearable.api.auth.application.service.AuthenticationService
import com.openearable.api.common.model.http.RestResponse
import com.openearable.api.user.application.service.UserService
import com.openearable.api.user.model.http.CompletePhotoUploadRequest
import com.openearable.api.user.model.http.UploadPhotoRequest
import jakarta.validation.Valid
import org.springframework.http.MediaType
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/user", produces = [MediaType.APPLICATION_JSON_VALUE])
class UserAPI(
    private val authenticationService: AuthenticationService,
    private val userService: UserService,
) {
    @GetMapping
    fun getUser(authentication: Authentication): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return userService
            .getUser(userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })
    }

    @PostMapping("/photo", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun uploadNewPhoto(
        @RequestBody(required = true) @Valid request: UploadPhotoRequest,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return userService
            .uploadNewPhoto(request, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })
    }

    @PutMapping("/photo/complete")
    fun completePhotoUpload(
        @RequestBody(required = true) @Valid request: CompletePhotoUploadRequest,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return userService
            .completePhotoUpload(request, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })
    }

    @DeleteMapping("/photo")
    fun removePhoto(authentication: Authentication): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return userService
            .removePhoto(userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.noContent(it) })
    }

    @DeleteMapping
    fun deleteAccount(authentication: Authentication): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return userService
            .deleteAccount(userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.noContent(it) })
    }
}

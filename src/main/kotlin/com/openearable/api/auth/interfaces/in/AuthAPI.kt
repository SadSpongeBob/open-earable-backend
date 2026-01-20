package com.openearable.api.auth.interfaces.`in`

import com.openearable.api.auth.application.service.AuthenticationService
import com.openearable.api.auth.model.http.AuthenticationRequest
import com.openearable.api.auth.model.http.RefreshTokenRequest
import com.openearable.api.auth.model.http.SignUpRequest
import com.openearable.api.auth.model.http.UpdateProfileRequest
import com.openearable.api.common.model.http.RestResponse
import jakarta.validation.Valid
import org.springframework.http.MediaType
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/auth", produces = [MediaType.APPLICATION_JSON_VALUE])
class AuthAPI(private val authenticationService: AuthenticationService) {
    @PostMapping("/register", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun register(@Valid @RequestBody(required = true) signUpRequest: SignUpRequest): RestResponse {
        return authenticationService
            .register(signUpRequest)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })
    }

    @PostMapping("/authentication", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun authenticate(
        @Valid @RequestBody(required = true) authRequest: AuthenticationRequest
    ): RestResponse =
        authenticationService
            .authentication(authRequest)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })

    @PostMapping("/refresh", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun refreshAccessToken(
        @Valid @RequestBody(required = true) request: RefreshTokenRequest
    ): RestResponse =
        authenticationService
            .refreshAccessToken(request)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })

    @DeleteMapping("/{emailAddress}/reset-password")
    fun resetPassword(@PathVariable("emailAddress", required = true) emailAddress: String): RestResponse {
        return authenticationService.resetPassword(emailAddress)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.noContent(it) })
    }

    @PutMapping("/update", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun updateProfile(
        @Valid @RequestBody(required = true) request: UpdateProfileRequest,
        authentication: Authentication
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return authenticationService
            .updateProfile(request, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.noContent(it) })
    }
}

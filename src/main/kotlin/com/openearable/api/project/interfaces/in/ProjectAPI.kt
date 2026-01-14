package com.openearable.api.project.interfaces.`in`

import com.openearable.api.auth.application.service.AuthenticationService
import com.openearable.api.common.model.http.RestResponse
import com.openearable.api.project.application.service.ProjectService
import com.openearable.api.project.model.http.CreateProjectRequest
import jakarta.validation.Valid
import org.springframework.http.MediaType
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/project", produces = [(MediaType.APPLICATION_JSON_VALUE)])
class ProjectAPI(
    private val projectService: ProjectService,
    private val authenticationService: AuthenticationService,
) {
    @PostMapping(consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun createProject(
        @RequestBody(required = true) @Valid request: CreateProjectRequest,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return projectService
            .createProject(request, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.created(it) })
    }
}

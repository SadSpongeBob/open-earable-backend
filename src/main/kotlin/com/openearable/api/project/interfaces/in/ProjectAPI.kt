package com.openearable.api.project.interfaces.`in`

import com.openearable.api.auth.application.service.AuthenticationService
import com.openearable.api.common.model.http.RestResponse
import com.openearable.api.project.application.service.ProjectService
import com.openearable.api.project.model.http.AddProjectUserRequest
import com.openearable.api.project.model.http.CreateProjectRequest
import com.openearable.api.project.model.http.MoveRecordingRequest
import com.openearable.api.project.model.http.UpdateProjectRequest
import com.openearable.api.project.model.http.UpdateProjectUserRequest
import jakarta.validation.Valid
import org.springframework.http.MediaType
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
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

    @GetMapping
    fun getAllProjects(authentication: Authentication): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return projectService
            .getAllProjects(userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })
    }

    @GetMapping("/{projectId}")
    fun getProject(@PathVariable("projectId", required = true) projectId: String): RestResponse {
        return projectService
            .getProject(projectId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })
    }

    @PutMapping("/{projectId}", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun updateProject(
        @PathVariable("projectId", required = true) projectId: String,
        @RequestBody(required = true) @Valid request: UpdateProjectRequest,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return projectService
            .updateProject(projectId, request, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })
    }

    @GetMapping("/{projectId}/user")
    fun getProjectUsers(
        @PathVariable("projectId", required = true) projectId: String
    ): RestResponse {
        return projectService
            .getProjectUsers(projectId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })
    }

    @PostMapping("/{projectId}/user", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun addProjectUser(
        @PathVariable("projectId", required = true) projectId: String,
        @RequestBody(required = true) @Valid request: AddProjectUserRequest,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return projectService
            .addProjectUser(projectId, request, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.created(it) })
    }

    @PutMapping("/{projectId}/user", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun updateProjectUser(
        @PathVariable("projectId", required = true) projectId: String,
        @RequestBody(required = true) @Valid request: UpdateProjectUserRequest,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return projectService
            .updateProjectUserRole(projectId, request, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })
    }

    @DeleteMapping("/{projectId}/user")
    fun leaveProject(
        @PathVariable("projectId", required = true) projectId: String,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return projectService
            .leaveProject(projectId, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.noContent(it) })
    }

    @DeleteMapping("/{projectId}/user/{userId}")
    fun removeProjectUser(
        @PathVariable("projectId", required = true) projectId: String,
        @PathVariable("userId", required = true) userId: String,
        authentication: Authentication,
    ): RestResponse {
        val requestingUserId = authenticationService.extractUserIdFromAuth(authentication)
        return projectService
            .removeProjectUser(projectId, userId, requestingUserId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.noContent(it) })
    }

    @DeleteMapping("/{projectId}/delete")
    fun deleteProject(
        @PathVariable("projectId", required = true) projectId: String,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return projectService
            .deleteProject(projectId, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.noContent(it) })
    }

    @PostMapping("/{projectId}/duplicate")
    fun duplicateProject(
        @PathVariable("projectId", required = true) projectId: String,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return projectService
            .duplicateProject(projectId, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.created(it) })
    }

    @PutMapping("/recording", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun moveRecordings(
        @RequestBody(required = true) @Valid request: MoveRecordingRequest,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return projectService
            .moveRecordings(request, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })
    }
}

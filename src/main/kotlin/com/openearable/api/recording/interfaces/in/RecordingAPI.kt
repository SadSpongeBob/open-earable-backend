package com.openearable.api.recording.interfaces.`in`

import com.openearable.api.auth.application.service.AuthenticationService
import com.openearable.api.common.model.http.RestResponse
import com.openearable.api.recording.application.service.RecordingService
import com.openearable.api.recording.model.http.DuplicateRecordingRequest
import com.openearable.api.recording.model.http.UpdateRecordingRequest
import com.openearable.api.recording.model.http.UploadRecordingRequest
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
@RequestMapping("/api/recording", produces = [MediaType.APPLICATION_JSON_VALUE])
class RecordingAPI(
    private val recordingService: RecordingService,
    private val authenticationService: AuthenticationService,
) {
    @GetMapping
    fun getAllRecordings(authentication: Authentication): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return recordingService
            .getAllRecordings(userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })
    }

    @PostMapping(consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun uploadRecording(
        @RequestBody(required = true) @Valid request: UploadRecordingRequest,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return recordingService
            .uploadRecording(request, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.created(it) })
    }

    @PutMapping("/{recordingId}/complete")
    fun completeUpload(
        @PathVariable("recordingId", required = true) recordingId: String,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return recordingService
            .completeUpload(recordingId, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })
    }

    @PutMapping("/{recordingId}", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun updateRecording(
        @PathVariable("recordingId", required = true) recordingId: String,
        @RequestBody(required = true) @Valid request: UpdateRecordingRequest,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return recordingService
            .updateRecording(recordingId, request, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })
    }

    @DeleteMapping("/{recordingId}/delete")
    fun deleteRecording(
        @PathVariable("recordingId", required = true) recordingId: String,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return recordingService
            .deleteRecording(recordingId, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.noContent(it) })
    }

    @GetMapping("/{recordingId}")
    fun getRecording(
        @PathVariable("recordingId", required = true) recordingId: String,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return recordingService
            .getRecording(recordingId, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.ok(it) })
    }

    @PostMapping("/duplicate", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun duplicateRecordings(
        @RequestBody(required = true) @Valid request: DuplicateRecordingRequest,
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return recordingService
            .duplicateRecordings(request, userId)
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.created(it) })
    }
}

package com.openearable.api.recording.interfaces.`in`

import com.openearable.api.auth.application.service.AuthenticationService
import com.openearable.api.common.model.http.RestResponse
import com.openearable.api.recording.application.service.RecordingService
import com.openearable.api.recording.model.http.UploadRecordingRequest
import com.openearable.api.recording.model.http.UpdateRecordingRequest
import jakarta.validation.Valid
import org.springframework.http.MediaType
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/recording", produces = [MediaType.APPLICATION_JSON_VALUE])
class RecordingAPI(
    private val recordingService: RecordingService,
    private val authenticationService: AuthenticationService,
) {
    @GetMapping
    fun getAllProjectlessRecordings(
        authentication: Authentication,
    ): RestResponse {
        val userId = authenticationService.extractUserIdFromAuth(authentication)
        return recordingService
            .getAllProjectlessRecordings(userId)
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

    @PutMapping(value = ["/{recordingId}"], consumes = [MediaType.APPLICATION_JSON_VALUE])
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
            .fold(ifLeft = { RestResponse.ko(it) }, ifRight = { RestResponse.deleted(it) })
    }
}

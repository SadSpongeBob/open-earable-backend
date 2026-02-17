package com.openearable.api.user.application.service

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.right
import com.openearable.api.common.model.error.ResourceError
import com.openearable.api.project.application.service.ProjectService
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.recording.application.service.RecordingService
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.storage.interfaces.out.StorageClient
import com.openearable.api.storage.model.utils.S3KeyFactory
import com.openearable.api.user.interfaces.out.UserRepository
import com.openearable.api.user.model.http.CompletePhotoUploadRequest
import com.openearable.api.user.model.http.UploadPhotoRequest
import com.openearable.api.user.model.http.UploadPhotoResponse
import com.openearable.api.user.model.http.UserDto
import com.openearable.api.user.model.mapper.UserMapper
import mu.KotlinLogging
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.stereotype.Service

private val logger = KotlinLogging.logger {}

@Service
class UserService(
    private val userRepository: UserRepository,
    private val storageClient: StorageClient,
    private val projectRepository: ProjectRepository,
    private val recordingRepository: RecordingRepository,
    private val projectService: ProjectService,
    private val recordingService: RecordingService,
) {
    /**
     * Generates presigned URL for uploading user profile picture to S3.
     *
     * @param request File metadata (content type)
     * @param userId User uploading the photo
     * @return UploadPhotoResponse with presigned PUT URL
     * @author SadSpongebob
     */
    fun uploadNewPhoto(
        request: UploadPhotoRequest,
        userId: String,
    ): Either<ResourceError, UploadPhotoResponse> {
        return Either.catch {
                val photoKey = S3KeyFactory.imageKey(userId, "profile_picture")
                val presigned = storageClient.generatePutUrl(photoKey, request.contentType)
                UserMapper.mapPutToUploadResponse(presigned)
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
    }

    /**
     * Completes photo upload by validating file and replacing old profile picture.
     * Deletes old photo from S3 if it exists.
     *
     * @param request S3 key of uploaded photo
     * @param userId User completing the upload
     * @return Updated UserDto with photo URL
     * @author SadSpongebob
     */
    fun completePhotoUpload(
        request: CompletePhotoUploadRequest,
        userId: String,
    ): Either<ResourceError, UserDto> {
        return Either.catch {
                val key = request.key
                val user =
                    userRepository.findById(userId).orElseThrow {
                        UsernameNotFoundException("User with userId: $userId not found")
                    }

                val fileMetadata = storageClient.getFileMetadata(key)
                if (fileMetadata == null || fileMetadata.sizeBytes <= 0) {
                    return@catch ResourceError.BadRequestError(
                            "Upload for file with key: $key isn't finalized"
                        )
                        .left()
                }

                user.pictureKey?.let { oldKey -> storageClient.deleteFile(oldKey) }
                user.pictureKey = key
                val updated = userRepository.save(user)
                val photoUrl = storageClient.generateGetUrl(key)
                UserMapper.mapEntityToDto(updated, photoUrl).right()
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
            .flatMap { it }
    }

    /**
     * Removes user profile picture and deletes from S3.
     *
     * @param userId User removing the photo
     * @return Unit on success
     * @author SadSpongebob
     */
    fun removePhoto(userId: String): Either<ResourceError, Unit> {
        return Either.catch {
                val user =
                    userRepository.findById(userId).orElseThrow {
                        UsernameNotFoundException("User with userId: $userId not found")
                    }

                user.pictureKey?.let { oldKey -> storageClient.deleteFile(oldKey) }
                user.pictureKey = null
                userRepository.save(user).let {}
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
    }

    /**
     * Retrieves user profile with photo URL if available.
     *
     * @param userId User to retrieve
     * @return UserDto with profile and photo details
     * @author mayasjain
     */
    fun getUser(userId: String): Either<ResourceError, UserDto> {
        return Either.catch {
                val user =
                    userRepository.findById(userId).orElseThrow {
                        UsernameNotFoundException("User with userId: $userId not found")
                    }

                val photoUrl = user.pictureKey?.let { key -> storageClient.generateGetUrl(key) }
                UserMapper.mapEntityToDto(user, photoUrl).right()
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
            .flatMap { it }
    }

    /**
     * Deletes user account and all associated data.
     * Removes owned projects, leaves participating projects, deletes orphaned recordings and S3 files.
     *
     * @param userId User to delete
     * @return Unit on success
     * @author mayasjain
     */
    fun deleteAccount(userId: String): Either<ResourceError, Unit> {
        return Either.catch {
                val user =
                    userRepository.findById(userId).orElseThrow {
                        UsernameNotFoundException("User with userId: $userId not found")
                    }

                val ownedProjects = projectRepository.findAllByOwnerId(userId)
                ownedProjects.forEach { project ->
                    projectService.deleteProject(project.projectId, userId).onLeft {
                        return@catch ResourceError.InternalError(
                                "Project with projectId: ${project.projectId} could not be deleted"
                            )
                            .left()
                    }
                }

                val participatingProjects = projectRepository.findAllByUserId(userId)
                participatingProjects.forEach { project ->
                    project.users = project.users.filter { it.userId != userId }
                    projectRepository.save(project)
                }

                val orphanedRecordings =
                    recordingRepository.findAllByUserId(userId).filter { it.projectId == null }

                orphanedRecordings.forEach { recording ->
                    recordingService.deleteRecording(recording.recordingId, userId).onLeft {
                        logger.warn {
                            "Failed to delete orphaned recording with recordingId: ${recording.recordingId} for userId: $userId. Error: $it. This can be cleaned up later."
                        }
                    }
                }

                user.pictureKey?.let { storageClient.deleteFile(it) }

                userRepository.delete(user).right()
            }
            .onLeft {
                logger.error {
                    "An unexpected error occurred: ${it.message}, and the stackTrace is: ${it.stackTraceToString()}"
                }
            }
            .mapLeft { ResourceError.InternalError() }
            .flatMap { it }
    }
}

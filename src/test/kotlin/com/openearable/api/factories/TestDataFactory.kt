package com.openearable.api.factories

import com.openearable.api.auth.model.entity.RefreshTokenEntity
import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.project.model.entity.ProjectEntity
import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.user.model.entity.UserEntity
import io.github.serpro69.kfaker.Faker

/**
 * Factory for generating test data using kotlin-faker.
 * Creates realistic but randomized test entities.
 *
 * Usage:
 * ```
 * val testUser = TestDataFactory.createUser()
 * val testProject = TestDataFactory.createProject(userId = testUser.userId)
 * ```
 */
@Suppress("unused")
object TestDataFactory {

    private val faker = Faker()

    // ==================== User Entity ====================

    fun createUser(
        userId: String = IdGenerator.generateId("usr"),
        emailAddress: String = faker.internet.safeEmail(),
        password: String = "TestPassword123!",
        name: String = faker.name.name(),
        pictureKey: String? = null,
    ): UserEntity {
        return UserEntity(
            userId = userId,
            emailAddress = emailAddress,
            password = password,
            name = name,
            pictureKey = pictureKey,
        )
    }

    // ==================== Project Entity ====================

    fun createProject(
        projectId: String = IdGenerator.generateId("prj"),
        ownerId: String = IdGenerator.generateId("usr"),
        projectName: String = faker.company.industry(),
        recordingIds: List<String> = emptyList(),
        users: List<ProjectEntity.ProjectUser> = listOf(
            ProjectEntity.ProjectUser(
                userId = ownerId,
                role = ProjectEntity.ProjectRole.OWNER
            )
        ),
    ): ProjectEntity {
        return ProjectEntity(
            projectId = projectId,
            projectName = projectName,
            users = users,
            ownerId = ownerId,
            recordingIds = recordingIds,
        )
    }

    // ==================== Recording Entity ====================

    fun createRecording(
        recordingId: String = IdGenerator.generateId("rec"),
        projectId: String? = IdGenerator.generateId("prj"),
        userId: String = IdGenerator.generateId("usr"),
        name: String = faker.file.extension(),
        thumbnailKey: String? = null,
        video: RecordingEntity.File = createFile(),
        sensors: List<RecordingEntity.Sensor> = emptyList(),
    ): RecordingEntity {
        return RecordingEntity(
            recordingId = recordingId,
            projectId = projectId,
            userId = userId,
            name = name,
            thumbnailKey = thumbnailKey,
            video = video,
            sensors = sensors,
        )
    }

    private fun createFile(): RecordingEntity.File {
        return RecordingEntity.File(
            filename = "test_recording_${faker.random.randomString(8)}.mp4",
            key = "recordings/${faker.random.randomString(10)}/data.zip",
            timestamp = java.time.Instant.now(),
            contentType = RecordingEntity.ContentType.MP4,
            sizeBytes = faker.random.nextLong(1000000L)
        )
    }

    // ==================== Refresh Token Entity ====================

    @Suppress("unused")
    fun createRefreshToken(
        token: String = faker.random.randomString(64),
        userId: String = IdGenerator.generateId("usr"),
        expiration: Long = 604800L, // 7 days in seconds
    ): RefreshTokenEntity {
        return RefreshTokenEntity(
            token = token,
            userId = userId,
            expiration = expiration,
        )
    }

    // ==================== Bulk Creation Methods ====================

    @Suppress("unused")
    fun createUsers(count: Int): List<UserEntity> {
        return (1..count).map { createUser() }
    }

    @Suppress("unused")
    fun createProjects(count: Int, ownerId: String? = null): List<ProjectEntity> {
        return (1..count).map { createProject(ownerId = ownerId ?: IdGenerator.generateId("usr")) }
    }

    @Suppress("unused")
    fun createRecordings(count: Int, projectId: String? = null, userId: String? = null): List<RecordingEntity> {
        return (1..count).map {
            createRecording(
                projectId = projectId,
                userId = userId ?: IdGenerator.generateId("usr")
            )
        }
    }
}


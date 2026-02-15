package com.openearable.api.common

import com.openearable.api.auth.interfaces.out.RefreshTokenRepository
import com.openearable.api.project.interfaces.out.ProjectRepository
import com.openearable.api.recording.interfaces.out.RecordingRepository
import com.openearable.api.user.interfaces.out.UserRepository
import io.mockk.mockk

/**
 * Factory for creating mocked repositories used in service unit tests.
 * Each function returns a mock with default behavior that can be further customized.
 *
 * Usage:
 * ```
 * val mockUserRepository = createMockUserRepository()
 * every { mockUserRepository.findById(any()) } returns Optional.empty()
 * ```
 */
@Suppress("unused")
object MockRepositories {

    /**
     * Create a mocked UserRepository
     */
    @Suppress("unused")
    fun createMockUserRepository(): UserRepository {
        return mockk(relaxed = true)
    }

    /**
     * Create a mocked ProjectRepository
     */
    @Suppress("unused")
    fun createMockProjectRepository(): ProjectRepository {
        return mockk(relaxed = true)
    }

    /**
     * Create a mocked RecordingRepository
     */
    @Suppress("unused")
    fun createMockRecordingRepository(): RecordingRepository {
        return mockk(relaxed = true)
    }

    /**
     * Create a mocked RefreshTokenRepository
     */
    @Suppress("unused")
    fun createMockRefreshTokenRepository(): RefreshTokenRepository {
        return mockk(relaxed = true)
    }
}



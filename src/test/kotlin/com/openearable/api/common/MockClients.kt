package com.openearable.api.common

import com.openearable.api.auth.interfaces.out.EmailClient
import com.openearable.api.storage.interfaces.out.StorageClient
import io.mockk.mockk

/**
 * Factory for creating mocked external clients used in service unit tests.
 * Each function returns a mock with default behavior that can be further customized.
 *
 * Usage:
 * ```
 * val mockStorageClient = createMockStorageClient()
 * every { mockStorageClient.generatePutUrl(any(), any()) } returns mockk()
 * ```
 */
@Suppress("unused")
object MockClients {

    /**
     * Create a mocked StorageClient for S3 operations
     */
    @Suppress("unused")
    fun createMockStorageClient(): StorageClient {
        return mockk(relaxed = true)
    }

    /**
     * Create a mocked EmailClient for email operations
     */
    @Suppress("unused")
    fun createMockEmailClient(): EmailClient {
        return mockk(relaxed = true)
    }
}

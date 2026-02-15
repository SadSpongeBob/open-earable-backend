package com.openearable.api.common

/**
 * Common test constants used across all unit tests.
 * Provides fixed test data for consistent test behavior.
 */
@Suppress("unused")
object TestConstants {

    // User related
    const val TEST_USER_ID = "test-user-123"
    const val TEST_USER_EMAIL = "test@example.com"
    const val TEST_USER_NAME = "Test User"
    const val TEST_USER_PASSWORD = "TestPassword123!"
    @Suppress("unused")
    const val TEST_USER_PASSWORD_ENCODED = "\$2a\$10\$N9qo8uLOickgx2ZMRZoMyeIjZAgcg7b3XeKeUxWdeS86E36gBS/O2" // bcrypt of "password"

    // Project related
    @Suppress("unused")
    const val TEST_PROJECT_ID = "test-project-456"
    @Suppress("unused")
    const val TEST_PROJECT_NAME = "Test Project"
    @Suppress("unused")
    const val TEST_PROJECT_DESCRIPTION = "A test project"

    // Recording related
    @Suppress("unused")
    const val TEST_RECORDING_ID = "test-recording-789"
    @Suppress("unused")
    const val TEST_RECORDING_NAME = "Test Recording"

    // Token related
    @Suppress("unused")
    const val TEST_ACCESS_TOKEN = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.test"
    @Suppress("unused")
    const val TEST_REFRESH_TOKEN = "refresh-token-test-12345"
    @Suppress("unused")
    const val TEST_JWT_SECRET = "c2VjcmV0a2V5Zm9ydGVzdGluZ3B1cnBvc2VzaW5iYXNlNjRlbmNvZGVkYjY0" // base64 encoded
    @Suppress("unused")
    const val TEST_JWT_ALGORITHM = "HS256"

    // Email related
    @Suppress("unused")
    const val TEST_EMAIL_FROM = "noreply@openearable.com"
    @Suppress("unused")
    const val TEST_EMAIL_SUBJECT = "Test Subject"

    // S3 related
    @Suppress("unused")
    const val TEST_S3_BUCKET = "test-bucket"
    @Suppress("unused")
    const val TEST_S3_KEY = "test/key/file.txt"

    // Pagination
    @Suppress("unused")
    const val TEST_PAGE_SIZE = 10
    @Suppress("unused")
    const val TEST_PAGE_NUMBER = 0

    // Timeouts and expiration
    @Suppress("unused")
    const val TEST_ACCESS_TOKEN_EXPIRATION_MS = 900000L // 15 minutes
    @Suppress("unused")
    const val TEST_REFRESH_TOKEN_EXPIRATION_MS = 604800000L // 7 days
}

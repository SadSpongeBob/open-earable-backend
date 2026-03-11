package com.openearable.api.infrastructure

import io.github.serpro69.kfaker.Faker
import org.junit.jupiter.api.DisplayName

/**
 * Base class to be used in service tests. Provides common configuration values.
 *
 * @author mayasjain
 */
@DisplayName("Service Unit Tests")
abstract class BaseServiceTest {
    protected val accessTokenExpiration = 86400000L
    protected val refreshTokenExpiration = 86400000L
    protected val faker = Faker()
    protected val tokenSecret = "dGVzdFNlY3JldEtleUZvckpXVFRlc3RpbmdQdXJwb3NlcwoK"
    protected val tokenAlgorithm = "HmacSHA256"
}

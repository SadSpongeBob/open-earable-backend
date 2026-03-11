package com.openearable.api.infrastructure

import mu.KotlinLogging
import org.junit.jupiter.api.AfterEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.ApplicationContext
import org.springframework.data.repository.CrudRepository

private val logger = KotlinLogging.logger {}

/**
 * Base class to be used in integration tests.
 * - Injects the environment through [IntegrationTest] tag.
 * - Clears repositories after usage.
 *
 * @author SadSpongeBob
 */
@IntegrationTest
abstract class AbstractIntegrationTest {
    @Autowired private lateinit var applicationContext: ApplicationContext

    /**
     * Clears current state by wiping every repository clean and clearing auth token cache.
     *
     * @author SadSpongeBob
     */
    @AfterEach
    fun clearState() {
        val repos = applicationContext.getBeansOfType(CrudRepository::class.java)
        repos.forEach { (_, repo) ->
            try {
                repo.deleteAll()
            } catch (ex: Exception) {
                logger.warn {
                    "Could not clear repo ${repo.javaClass.simpleName} due to: ${ex.message}"
                }
            }
        }

        // Clear token cache to prevent stale tokens from previous tests affecting subsequent tests
        if (this is RestTestClient) {
            this.clearTokenCache()
        }
    }
}

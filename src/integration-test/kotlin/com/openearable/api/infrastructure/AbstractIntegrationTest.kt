package com.openearable.api.infrastructure

import com.openearable.api.auth.application.service.AuthUserDetailsService
import com.openearable.api.user.interfaces.out.UserRepository
import io.mockk.every
import io.mockk.spyk
import mu.KotlinLogging
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.test.util.TestPropertyValues
import org.springframework.context.ApplicationContext
import org.springframework.context.ApplicationContextInitializer
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.data.repository.CrudRepository
import org.springframework.security.core.userdetails.User
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.ContextConfiguration
import org.testcontainers.containers.GenericContainer
import org.testcontainers.elasticsearch.ElasticsearchContainer
import org.testcontainers.lifecycle.Startables
import java.time.Duration.ofSeconds
import java.util.stream.Stream

private val logger = KotlinLogging.logger {}

/**
 * Base class to be used in integration tests.
 *
 * - Configures test containers for the testing environment.
 * - Mocks authentication for user switching.
 * - Cleans up after tests.
 *
 * @author SadSpongeBob
 */
@ContextConfiguration(initializers = [AbstractIntegrationTest.Initializer::class])
@ActiveProfiles("test")
@Import(AbstractIntegrationTest.MockAuthUserDetailsServiceConfig::class)
open class AbstractIntegrationTest {
    @Autowired
    private lateinit var applicationContext: ApplicationContext

    @Autowired lateinit var authUserDetailsService: AuthUserDetailsService

    internal class Initializer : ApplicationContextInitializer<ConfigurableApplicationContext> {
        override fun initialize(applicationContext: ConfigurableApplicationContext) {
            startContainers()
            createConnectionConfiguration(applicationContext)
        }

        companion object {
            private var dbContainer =
                ElasticsearchContainer("docker.elastic.co/elasticsearch/elasticsearch:8.4.0")
                    .withStartupTimeout(ofSeconds(60))
                    .withEnv("discovery.type", "single-node")
                    .withEnv("cluster.name", "elasticsearch")
                    .withEnv("xpack.security.enabled", "false")
                    .withEnv("xpack.security.enrollment.enabled", "false")
                    .withAccessToHost(true)

            private var redisContainer = GenericContainer("redis:latest").withExposedPorts(6379)

            private fun startContainers() {
                dbContainer.withReuse(true)

                Startables.deepStart(Stream.of(dbContainer, redisContainer)).join()
            }

            private fun createConnectionConfiguration(
                applicationContext: ConfigurableApplicationContext
            ) {
                val values =
                    TestPropertyValues.of(
                        "spring.elasticsearch.uris=" + "http://" + dbContainer.httpHostAddress,
                        "spring.data.redis.host=" + redisContainer.host,
                        "spring.data.redis.port=" + redisContainer.getMappedPort(6379),
                    )
                values.applyTo(applicationContext)
            }
        }
    }

    /**
     * Mocks the [AuthUserDetailsService] to allow mocking authentications.
     *
     * @see mockAuth
     * @author SadSpongeBob
     */
    @TestConfiguration
    class MockAuthUserDetailsServiceConfig(
        private val userRepository: UserRepository
    ) {

        @Bean
        fun authUserDetailsService(): AuthUserDetailsService =
            spyk(AuthUserDetailsService(userRepository = userRepository))
    }

    /**
     * Mocks the current authentication, allowing to pass in `userId` for tests.
     *
     * @author SadSpongeBob
     */
    @BeforeEach
    open fun mockAuth() {
        every { authUserDetailsService.loadUserByUserId(any()) } answers
            {
                val userId = firstArg<String>()
                logger.info { "Mocking authentication for user with userId: $userId" }
                User.builder().username(userId).password("").authorities(emptyList()).build()
            }
    }

    @AfterEach
    open fun tearDown() {
        clearState()
    }

    /**
     * Clears each [CrudRepository] by wiping each repository.
     */
    private fun clearState() {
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
    }
}
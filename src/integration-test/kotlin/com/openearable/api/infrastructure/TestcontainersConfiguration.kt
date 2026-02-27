package com.openearable.api.infrastructure

import java.time.Duration.ofSeconds
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.testcontainers.containers.GenericContainer
import org.testcontainers.elasticsearch.ElasticsearchContainer

/**
 * Configures the docker containers used for testing.
 *
 * @author SadSpongeBob
 */
@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {
    @Bean
    @ServiceConnection
    fun elasticsearchContainer(): ElasticsearchContainer =
        ElasticsearchContainer("docker.elastic.co/elasticsearch/elasticsearch:8.12.2")
            .withStartupTimeout(ofSeconds(60))
            .withEnv("discovery.type", "single-node")
            .withEnv("cluster.name", "elasticsearch")
            .withEnv("xpack.security.enabled", "false")
            .withEnv("xpack.security.enrollment.enabled", "false")
            .withAccessToHost(true)

    @Bean
    @ServiceConnection(name = "redis")
    fun redisContainer(): GenericContainer<*> =
        GenericContainer("redis:latest").withExposedPorts(6379)
}

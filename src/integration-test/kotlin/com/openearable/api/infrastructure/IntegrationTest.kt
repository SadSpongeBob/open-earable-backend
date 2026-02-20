package com.openearable.api.infrastructure

import com.openearable.api.ApiApplication
import org.junit.jupiter.api.TestInstance
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import java.lang.annotation.Inherited

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@Inherited
@MustBeDocumented
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    classes = [ApiApplication::class],
)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration::class, MockSecurityConfig::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
annotation class IntegrationTest

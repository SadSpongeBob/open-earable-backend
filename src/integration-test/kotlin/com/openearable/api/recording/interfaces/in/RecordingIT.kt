package com.openearable.api.recording.interfaces.`in`

import com.openearable.api.common.model.util.IdGenerator
import com.openearable.api.factories.RecordingFactory
import com.openearable.api.infrastructure.RestTestClient
import com.openearable.api.recording.interfaces.out.RecordingRepository
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.ClassOrderer
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestClassOrder
import org.junit.jupiter.api.TestMethodOrder
import org.springframework.beans.factory.annotation.Autowired

@TestClassOrder(ClassOrderer.OrderAnnotation::class)
@DisplayName("Recording Module Integration Tester")
class RecordingIT : RestTestClient() {
    @Autowired private lateinit var recordingRepository: RecordingRepository

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(1)
    @DisplayName("Repository Test")
    inner class RepositoryTest {
        @Test
        @Order(1)
        @DisplayName("Recording Save + Load Trip Test")
        fun `recording save + load test`() {
            val userId = IdGenerator.generateId("usr")

            val recordingEntity = RecordingFactory.createRecordingEntity(userId = userId)

            recordingRepository.save(recordingEntity)

            val loaded = recordingRepository.findById(recordingEntity.recordingId)

            loaded.isPresent shouldBe true
            loaded.get().recordingId shouldBe recordingEntity.recordingId
            loaded.get().userId shouldBe userId
        }

        @Test
        @Order(2)
        @DisplayName("Recording Find All By User Test")
        fun `should find all recordings by user id test`() {
            val userId = IdGenerator.generateId("usr")

            val first = RecordingFactory.createRecordingEntity(userId = userId)
            val second = RecordingFactory.createRecordingEntity(userId = userId)
            recordingRepository.save(first)
            recordingRepository.save(second)

            val loaded = recordingRepository.findAllByUserId(userId)

            loaded shouldHaveSize 2
            val recordingIds = loaded.map { it.recordingId }
            recordingIds shouldContain first.recordingId
            recordingIds shouldContain second.recordingId
        }

        @Test
        @Order(3)
        @DisplayName("Recording Exists By Name And Project Test")
        fun `should exist by name and project id test`() {
            val projectId = IdGenerator.generateId("prj")
            val name = faker.funnyName.name()

            val recordingEntity =
                RecordingFactory.createRecordingEntity(projectId = projectId, name = name)
            recordingRepository.save(recordingEntity)

            val result = recordingRepository.existsByNameAndProjectId(name, projectId)
            result shouldBe true
        }

        @Test
        @Order(4)
        @DisplayName("Recording Exists By Name And User Test")
        fun `should exist by name, user id and project id null test`() {
            val name = faker.funnyName.name()
            val userId = IdGenerator.generateId("usr")

            val recordingEntity =
                RecordingFactory.createRecordingEntity(
                    userId = userId,
                    name = name,
                    projectId = null,
                )
            recordingRepository.save(recordingEntity)

            val result = recordingRepository.existsByNameAndUserIdAndProjectIdIsNull(name, userId)
            result shouldBe true
        }

        @Test
        @Order(5)
        @DisplayName("Recording Delete Test")
        fun `should delete recording test`() {
            val userId = IdGenerator.generateId("usr")

            val recordingEntity = RecordingFactory.createRecordingEntity(userId = userId)

            recordingRepository.save(recordingEntity)

            recordingRepository.delete(recordingEntity)

            recordingRepository.findById(recordingEntity.recordingId).isPresent shouldBe false
        }
    }
}

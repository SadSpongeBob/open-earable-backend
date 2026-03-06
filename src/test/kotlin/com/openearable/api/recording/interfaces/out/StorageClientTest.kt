package com.openearable.api.recording.interfaces.out

import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.storage.interfaces.out.StorageClient
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import java.net.URI
import java.time.Duration
import org.junit.jupiter.api.ClassOrderer
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestClassOrder
import org.junit.jupiter.api.TestMethodOrder
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest

@TestClassOrder(ClassOrderer.OrderAnnotation::class)
@DisplayName("Storage Client Unit Tests")
class StorageClientTest {
    private val s3Client = mockk<S3Client>()

    private val s3Presigner = mockk<S3Presigner>()
    private val expiresIn = Duration.ofMinutes(5)
    private val bucketName = "test-bucket"

    private val storageClientTest = StorageClient(s3Client, s3Presigner, expiresIn, bucketName)

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(1)
    @DisplayName("Generate Put Url Tests")
    inner class PutUrlTests {
        @Test
        @Order(1)
        @DisplayName("Should generate presigned PUT url with correct values")
        fun `should generate presigned put url`() {
            val key = "videos/test.mp4"
            val contentType = RecordingEntity.ContentType.MP4

            val presignedRequest = mockk<PresignedPutObjectRequest>()
            val url = URI.create("https://example.com/upload").toURL()

            every { presignedRequest.url() } returns url
            every { s3Presigner.presignPutObject(any<PutObjectPresignRequest>()) } returns
                presignedRequest

            val result = storageClientTest.generatePutUrl(key, contentType)

            result.url shouldBe url.toString()
            result.key shouldBe key
            result.requiredHeaders shouldBe mapOf("Content-Type" to contentType.mime)

            verify(exactly = 1) { s3Presigner.presignPutObject(any<PutObjectPresignRequest>()) }
        }

        @Test
        @Order(2)
        @DisplayName("Should pass correct bucket key and content type to presigner")
        fun `should pass correct request to presigner`() {
            val key = "videos/test.mp4"
            val contentType = RecordingEntity.ContentType.MP4

            val presignedRequest = mockk<PresignedPutObjectRequest>()
            every { presignedRequest.url() } returns
                URI.create("https://example.com/upload").toURL()

            val slot = slot<PutObjectPresignRequest>()

            every { s3Presigner.presignPutObject(capture(slot)) } returns presignedRequest

            storageClientTest.generatePutUrl(key, contentType)

            val putRequest = slot.captured.putObjectRequest()

            putRequest.bucket() shouldBe bucketName
            putRequest.key() shouldBe key
            putRequest.contentType() shouldBe contentType.mime

            verify(exactly = 1) { s3Presigner.presignPutObject(any<PutObjectPresignRequest>()) }
        }

        @Test
        @Order(3)
        @DisplayName("Should use default expiration when none provided")
        fun `should use default expiration`() {
            val key = "videos/test.mp4"
            val contentType = RecordingEntity.ContentType.MP4

            val presignedRequest = mockk<PresignedPutObjectRequest>()
            every { presignedRequest.url() } returns
                URI.create("https://example.com/upload").toURL()

            val slot = slot<PutObjectPresignRequest>()
            every { s3Presigner.presignPutObject(capture(slot)) } returns presignedRequest

            storageClientTest.generatePutUrl(key, contentType)

            slot.captured.signatureDuration() shouldBe expiresIn
        }

        @Test
        @Order(4)
        @DisplayName("Should use custom expiration when provided")
        fun `should use custom expiration`() {
            val key = "videos/test.mp4"
            val contentType = RecordingEntity.ContentType.MP4
            val customExpiry = Duration.ofMinutes(10)

            val presignedRequest = mockk<PresignedPutObjectRequest>()
            every { presignedRequest.url() } returns
                URI.create("https://example.com/upload").toURL()

            val slot = slot<PutObjectPresignRequest>()
            every { s3Presigner.presignPutObject(capture(slot)) } returns presignedRequest

            storageClientTest.generatePutUrl(key, contentType, customExpiry)

            slot.captured.signatureDuration() shouldBe customExpiry
        }

        @Test
        @Order(5)
        @DisplayName("Should propagate exception when presigner fails")
        fun `should propagate exception when presigner fails`() {
            val key = "videos/test.mp4"
            val contentType = RecordingEntity.ContentType.MP4

            every { s3Presigner.presignPutObject(any<PutObjectPresignRequest>()) } throws
                RuntimeException("presign failure")

            shouldThrow<RuntimeException> { storageClientTest.generatePutUrl(key, contentType) }

            verify(exactly = 1) { s3Presigner.presignPutObject(any<PutObjectPresignRequest>()) }
        }
    }

    @Nested
    @TestMethodOrder(MethodOrderer.OrderAnnotation::class)
    @Order(2)
    @DisplayName("Generate Get Url Tests")
    inner class GenerateGetUrlTest {
        @Test
        @Order(1)
        @DisplayName("Should generate presigned GET url with correct value")
        fun `should generate presigned get url`() {
            val key = "videos/test.mp4"
            val url = URI.create("https://example.com/download").toURL()
            val presignedRequest = mockk<PresignedGetObjectRequest>()

            every { presignedRequest.url() } returns url
            every { s3Presigner.presignGetObject(any<GetObjectPresignRequest>()) } returns
                presignedRequest

            val result = storageClientTest.generateGetUrl(key)

            result shouldBe url.toString()

            verify(exactly = 1) { s3Presigner.presignGetObject(any<GetObjectPresignRequest>()) }
        }

        @Test
        @Order(2)
        @DisplayName("Should pass correct bucket and key to presigner")
        fun `should pass correct request to get presigner`() {
            val key = "videos/test.mp4"
            val url = URI.create("https://example.com/download").toURL()
            val presignedRequest = mockk<PresignedGetObjectRequest>()
            val slot = slot<GetObjectPresignRequest>()

            every { presignedRequest.url() } returns url
            every { s3Presigner.presignGetObject(capture(slot)) } returns presignedRequest

            storageClientTest.generateGetUrl(key)

            val getRequest = slot.captured.objectRequest
            getRequest.bucket() shouldBe bucketName
            getRequest.key() shouldBe key

            verify(exactly = 1) { s3Presigner.presignGetObject(any<GetObjectPresignRequest>()) }
        }

        @Test
        @Order(3)
        @DisplayName("Should use default expiration when none provided")
        fun `should use default expiration for get url`() {
            val key = "videos/test.mp4"
            val url = URI.create("https://example.com/download").toURL()
            val presignedRequest = mockk<PresignedGetObjectRequest>()
            val slot = slot<GetObjectPresignRequest>()

            every { presignedRequest.url() } returns url
            every { s3Presigner.presignGetObject(capture(slot)) } returns presignedRequest

            storageClientTest.generateGetUrl(key)

            slot.captured.signatureDuration() shouldBe expiresIn
        }

        @Test
        @Order(4)
        @DisplayName("Should use custom expiration when provided")
        fun `should use custom expiration for get url`() {
            val key = "videos/test.mp4"
            val customExpiry = Duration.ofMinutes(10)
            val url = URI.create("https://example.com/download").toURL()
            val presignedRequest = mockk<PresignedGetObjectRequest>()
            val slot = slot<GetObjectPresignRequest>()

            every { presignedRequest.url() } returns url
            every { s3Presigner.presignGetObject(capture(slot)) } returns presignedRequest

            storageClientTest.generateGetUrl(key, customExpiry)

            slot.captured.signatureDuration() shouldBe customExpiry
        }

        @Test
        @Order(5)
        @DisplayName("Should propagate exception when get presigner fails")
        fun `should propagate exception when get presigner fails`() {
            val key = "videos/test.mp4"

            every { s3Presigner.presignGetObject(any<GetObjectPresignRequest>()) } throws
                RuntimeException("presign failure")

            shouldThrow<RuntimeException> { storageClientTest.generateGetUrl(key) }

            verify(exactly = 1) { s3Presigner.presignGetObject(any<GetObjectPresignRequest>()) }
        }
    }
}

package com.openearable.api.storage.interfaces.out

import com.openearable.api.recording.model.entity.RecordingEntity
import com.openearable.api.storage.model.dto.FileMetadata
import com.openearable.api.storage.model.dto.PresignedPut
import java.time.Duration
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.CopyObjectRequest
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.HeadObjectRequest
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest

@Service
class StorageClient(
    private val s3Client: S3Client,
    private val s3Presigner: S3Presigner,
    @Value("\${aws.s3.expiration}") private val expiresIn: Duration,
    @Value("\${aws.s3.bucketName}") private val bucketName: String,
) {
    fun generatePutUrl(
        key: String,
        contentType: RecordingEntity.ContentType,
        expires: Duration = expiresIn,
    ): PresignedPut {
        val putRequest =
            PutObjectRequest.builder().bucket(bucketName).key(key).contentType(contentType.mime).build()

        val presignRequest =
            PutObjectPresignRequest.builder()
                .signatureDuration(expires)
                .putObjectRequest(putRequest)
                .build()

        val presigned = s3Presigner.presignPutObject(presignRequest)

        return PresignedPut(
            url = presigned.url().toString(),
            requiredHeaders = mapOf("Content-Type" to contentType.mime),
            key = key,
        )
    }

    fun generateGetUrl(key: String, expires: Duration = expiresIn): String {
        val getRequest = GetObjectRequest.builder().bucket(bucketName).key(key).build()

        val presignRequest =
            GetObjectPresignRequest.builder()
                .signatureDuration(expires)
                .getObjectRequest(getRequest)
                .build()

        return s3Presigner.presignGetObject(presignRequest).url().toString()
    }

    fun getFileMetadata(key: String): FileMetadata? {
        return try {
            val response =
                s3Client.headObject(HeadObjectRequest.builder().bucket(bucketName).key(key).build())

            FileMetadata(
                contentType = response.contentType(),
                sizeBytes = response.contentLength(),
            )
        } catch (e: NoSuchKeyException) {
            null
        }
    }

    fun copyFile(sourceKey: String, destinationKey: String) {
        s3Client.copyObject(
            CopyObjectRequest.builder()
                .sourceBucket(bucketName)
                .sourceKey(sourceKey)
                .destinationBucket(bucketName)
                .destinationKey(destinationKey)
                .build()
        )
    }

    fun deleteFile(key: String) {
        s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucketName).key(key).build())
    }
}

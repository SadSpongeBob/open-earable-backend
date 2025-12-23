package com.openearable.api.storage.interfaces.out

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.presigner.S3Presigner

@Configuration
class AwsConfig(
    @Value("\${aws.region}") private val region: String
) {

    @Bean
    fun awsRegion(): Region = Region.of(region)

    @Bean
    fun credentialsProvider(): DefaultCredentialsProvider =
        DefaultCredentialsProvider.builder().build()

    @Bean
    fun s3Client(
        awsRegion: Region,
        credentialsProvider: DefaultCredentialsProvider
    ): S3Client =
        S3Client.builder()
            .region(awsRegion)
            .credentialsProvider(credentialsProvider)
            .build()

    @Bean
    fun s3Presigner(
        awsRegion: Region,
        credentialsProvider: DefaultCredentialsProvider
    ): S3Presigner =
        S3Presigner.builder()
            .region(awsRegion)
            .credentialsProvider(credentialsProvider)
            .build()
}

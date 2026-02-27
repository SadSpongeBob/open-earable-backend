package com.openearable.api.auth.interfaces.out

import com.openearable.api.common.factory.AuthFactory
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestMethodOrder
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender

@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
@DisplayName("Authentication Service Tests")
class EmailClientTest {
    private val emailSender = mockk<JavaMailSender>()
    private val senderAddress = AuthFactory.generateEmail()
    private val redirectBase = "test://app/reset-password?token="

    private val emailClient = EmailClient(emailSender, senderAddress, redirectBase)

    @Test
    @Order(1)
    @DisplayName("Should successfully send email")
    fun `should successfully send email`() {
        every { emailSender.send(any<SimpleMailMessage>()) } returns Unit

        val receiver = AuthFactory.generateEmail()
        val token = "mock.jwt.token"

        emailClient.sendEmail(receiver, token)
        verify(exactly = 1) { emailSender.send(any<SimpleMailMessage>()) }
    }
}

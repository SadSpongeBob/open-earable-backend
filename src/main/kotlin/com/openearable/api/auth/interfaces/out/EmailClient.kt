package com.openearable.api.auth.interfaces.out

import org.springframework.beans.factory.annotation.Value
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.stereotype.Component

@Component
class EmailClient(
    private val emailSender: JavaMailSender,
    @Value("\${spring.mail.username}") private val fromAddress: String,
    @Value("\${auth.email.redirectBase}") private val redirectBaseUrl: String
) {
    fun sendEmail(emailAddress: String, token: String) {
        val message = SimpleMailMessage()
        message.setTo(emailAddress)
        message.from = fromAddress
        message.subject = "Password Reset"
        message.text = "Click to reset your password:\n${redirectBaseUrl}${token}"
        emailSender.send(message);
    }
}

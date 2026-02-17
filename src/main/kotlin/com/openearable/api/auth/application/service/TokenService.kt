package com.openearable.api.auth.application.service

import com.openearable.api.common.model.util.IdGenerator
import io.jsonwebtoken.Claims
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.MalformedJwtException
import io.jsonwebtoken.UnsupportedJwtException
import io.jsonwebtoken.security.SignatureException
import java.util.*
import javax.crypto.spec.SecretKeySpec
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service

@Service
class TokenService(
    @Value("\${auth.jwt.secret}") private val secret: String,
    @Value("\${auth.jwt.algorithm}") private val algorithm: String,
) {
    private val signingKey: SecretKeySpec
        get() {
            val keyBytes: ByteArray = Base64.getDecoder().decode(secret)
            return SecretKeySpec(keyBytes, 0, keyBytes.size, algorithm)
        }

    /**
     * Generates a signed JWT token with subject, expiration, and optional claims.
     *
     * @param subject User ID for the token
     * @param expiration Token expiration date
     * @param additionalClaims Optional claims to include
     * @return Signed JWT token string
     * @author SadSpongebob
     */
    fun generateToken(
        subject: String,
        expiration: Date,
        additionalClaims: Map<String, Any> = emptyMap(),
    ): String {
        val jtiClaim = "jti" to IdGenerator.generateId("jwt")
        return Jwts.builder()
            .setClaims(additionalClaims.plus(jtiClaim))
            .setSubject(subject)
            .setIssuedAt(Date(System.currentTimeMillis()))
            .setExpiration(expiration)
            .signWith(signingKey)
            .compact()
    }

    /**
     * Extracts user ID from JWT token, validating signature and expiration.
     *
     * @param token JWT token to parse
     * @return User ID (subject claim)
     * @throws ExpiredJwtException if token expired
     * @throws SignatureException if signature invalid
     * @throws MalformedJwtException if token malformed
     * @author SadSpongebob
     */
    @Throws(
        ExpiredJwtException::class,
        UnsupportedJwtException::class,
        MalformedJwtException::class,
        SignatureException::class,
        IllegalArgumentException::class,
    )
    fun extractUserId(token: String): String {
        return extractAllClaims(token).subject
    }

    private fun extractAllClaims(token: String): Claims {
        return Jwts.parserBuilder().setSigningKey(signingKey).build().parseClaimsJws(token).body
    }
}

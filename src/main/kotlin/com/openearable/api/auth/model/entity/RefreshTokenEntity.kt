package com.openearable.api.auth.model.entity

import org.springframework.data.annotation.Id
import org.springframework.data.redis.core.RedisHash
import org.springframework.data.redis.core.TimeToLive
import org.springframework.data.redis.core.index.Indexed

@RedisHash(value = "refreshToken")
data class RefreshTokenEntity(
    @Id @Indexed
    val token: String,
    val userId: String,
    @TimeToLive
    val expiration: Long
)

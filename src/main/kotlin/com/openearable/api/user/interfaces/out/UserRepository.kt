package com.openearable.api.user.interfaces.out

import com.openearable.api.user.model.entity.UserEntity
import java.util.*
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository
import org.springframework.stereotype.Repository

@Repository
interface UserRepository : ElasticsearchRepository<UserEntity, String> {
    fun findByEmailAddress(emailAddress: String): Optional<UserEntity>

    fun existsByEmailAddress(emailAddress: String): Boolean

    fun findAllByUserIdIn(userIds: Collection<String>): List<UserEntity>
}

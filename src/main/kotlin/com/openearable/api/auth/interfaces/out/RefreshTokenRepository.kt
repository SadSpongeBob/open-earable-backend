package com.openearable.api.auth.interfaces.out

import com.openearable.api.auth.model.entity.RefreshTokenEntity
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository

@Repository interface RefreshTokenRepository : CrudRepository<RefreshTokenEntity, String>

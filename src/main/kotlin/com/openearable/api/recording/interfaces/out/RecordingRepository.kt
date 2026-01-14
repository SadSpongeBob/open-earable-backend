package com.openearable.api.recording.interfaces.out

import com.openearable.api.recording.model.entity.RecordingEntity
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository
import org.springframework.stereotype.Repository

@Repository
interface RecordingRepository : ElasticsearchRepository<RecordingEntity, String> {
    fun findAllByUserId(userId: String): List<RecordingEntity>

    fun findAllByUserIdAndProjectIdIsNull(userId: String): List<RecordingEntity>

    fun existsByNameAndProjectId(name: String, projectId: String): Boolean

    fun existsByNameAndUserIdAndProjectIdIsNull(name: String, userId: String): Boolean

    fun existsByNameAndProjectIdAndRecordingIdNot(
        name: String,
        projectId: String,
        recordingId: String,
    ): Boolean

    fun existsByNameAndUserIdAndProjectIdIsNullAndRecordingIdNot(
        name: String,
        userId: String,
        recordingId: String,
    ): Boolean
}

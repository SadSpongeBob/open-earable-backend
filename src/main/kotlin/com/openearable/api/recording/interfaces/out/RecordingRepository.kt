package com.openearable.api.recording.interfaces.out

import com.openearable.api.recording.model.entity.RecordingEntity
import org.springframework.data.elasticsearch.annotations.Query
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository
import org.springframework.stereotype.Repository

@Repository
interface RecordingRepository : ElasticsearchRepository<RecordingEntity, String> {
    fun findAllByUserId(userId: String): List<RecordingEntity>

    fun existsByNameAndProjectId(name: String, projectId: String): Boolean

    @Query(
        """
        {
          "bool": {
            "must": [
              { "term": { "name": "?0" } },
              { "term": { "userId": "?1" } }
            ],
            "must_not": [
              { "exists": { "field": "projectId" } }
            ]
          }
        }
        """
    )
    fun existsByNameAndUserId(name: String, userId: String): Boolean
}

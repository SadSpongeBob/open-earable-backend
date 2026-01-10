package com.openearable.api.project.interfaces.out

import com.openearable.api.project.model.entity.ProjectEntity
import org.springframework.data.elasticsearch.annotations.Query
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository
import org.springframework.stereotype.Repository

@Repository
interface ProjectRepository : ElasticsearchRepository<ProjectEntity, String> {
    fun findAllByOwnerId(ownerId: String): List<ProjectEntity>

    @Query(
        """
        {
          "query": {
            "nested": {
              "path": "users",
              "query": {
                "term": {
                  "users.userId": "?0"
                }
              }
            }
          }
        }
        """
    )
    fun findAllByUserId(userId: String): List<ProjectEntity>
}

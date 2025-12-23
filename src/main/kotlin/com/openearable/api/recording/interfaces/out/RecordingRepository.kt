package com.openearable.api.recording.interfaces.out

import com.openearable.api.recording.model.entity.RecordingEntity
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository
import org.springframework.stereotype.Repository

@Repository interface RecordingRepository : ElasticsearchRepository<RecordingEntity, String>

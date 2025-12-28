package com.openearable.api.common.model.util
import org.bson.types.ObjectId

object IdGenerator {
    fun generateId(prefix: String): String = prefix + "_" + ObjectId()
}

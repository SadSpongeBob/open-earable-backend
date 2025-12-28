package com.openearable.api.common.model.validation

import jakarta.validation.Constraint
import jakarta.validation.Payload
import kotlin.reflect.KClass

/**
 * Is a validator annotation to apply to request `fields`. Example usage:
 * ```
 *      @field: ValidEmail
 *      val mail: String
 * ```
 *
 * @see EmailAnnotationValidator
 * @author SadSpongeBob
 */
@Target(AnnotationTarget.FIELD, AnnotationTarget.PROPERTY_GETTER)
@Retention(AnnotationRetention.RUNTIME)
@Constraint(validatedBy = [EmailAnnotationValidator::class])
annotation class ValidEmail(
    val message: String = "Email is not valid",
    val groups: Array<KClass<*>> = [],
    val payload: Array<KClass<out Payload>> = [],
)

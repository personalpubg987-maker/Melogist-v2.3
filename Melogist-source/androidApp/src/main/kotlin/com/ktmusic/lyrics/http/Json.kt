package com.ktmusic.lyrics.http

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

// Tiny null-safe JSON navigation, so a changed API field means "not found", not a crash.
internal operator fun JsonElement?.get(key: String): JsonElement? = (this as? JsonObject)?.get(key)
internal val JsonElement?.array: List<JsonElement> get() = (this as? JsonArray).orEmpty()
internal val JsonElement?.string: String? get() = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content
internal val JsonElement?.number: Double? get() = (this as? JsonPrimitive)?.let { it.doubleOrNull ?: it.content.toDoubleOrNull() }
internal val JsonElement?.boolean: Boolean? get() = (this as? JsonPrimitive)?.booleanOrNull

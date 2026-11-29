package lionstore.app.project.afm

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Операції по-записного синку (POST /store/apply): застосунок надсилає лише
 * змінені документи, а не знімок колекції — один маленький запит на дію,
 * паралельна робота з двох пристроїв не затирає чужі записи.
 * Сервер приймає операції тільки над дозволеними колекціями (allowlist).
 */

internal fun deltaUpsert(col: String, match: String, items: List<JsonElement>): JsonObject =
    buildJsonObject {
        put("op", "upsert")
        put("col", col)
        put("match", match)
        put("items", JsonArray(items))
    }

internal fun deltaInsert(col: String, items: List<JsonElement>): JsonObject =
    buildJsonObject {
        put("op", "insert")
        put("col", col)
        put("items", JsonArray(items))
    }

internal fun deltaDelete(col: String, field: String, values: List<JsonPrimitive>): JsonObject =
    buildJsonObject {
        put("op", "delete")
        put("col", col)
        put("field", field)
        put("values", JsonArray(values))
    }

internal fun deltaMeta(col: String, meta: JsonElement): JsonObject =
    buildJsonObject {
        put("op", "meta")
        put("col", col)
        put("meta", meta)
    }

internal fun deltaInts(values: Collection<Int>): List<JsonPrimitive> = values.map { JsonPrimitive(it) }

internal fun deltaStrings(values: Collection<String>): List<JsonPrimitive> = values.map { JsonPrimitive(it) }

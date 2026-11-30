package dev.chungjungsoo.gptmobile.data.database.entity

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Serializable
data class WebSource(val title: String, val url: String)

@Serializable
data class WebMetadata(val annotations: JsonArray? = null, val serverToolCalls: JsonArray? = null)

private fun MessageV2.effectiveWebMetadata(): WebMetadata? = runCatching {
    val raw = revisions.getOrNull(activeRevisionIndex)?.webMetadata ?: webMetadata
    Json.decodeFromString<WebMetadata>(raw)
}.getOrNull()

fun MessageV2.effectiveServerToolCalls(): JsonArray? = effectiveWebMetadata()?.serverToolCalls

fun MessageV2.effectiveWebSources(): List<WebSource> = effectiveWebMetadata()?.annotations.orEmpty().mapNotNull { annotation ->
    runCatching {
        val obj = annotation.jsonObject
        if (obj["type"]?.jsonPrimitive?.contentOrNull != "url_citation") return@runCatching null
        val citation = obj["url_citation"]!!.jsonObject
        val url = citation["url"]!!.jsonPrimitive.content
        val uri = java.net.URI(url)
        if (uri.scheme?.lowercase() !in listOf("http", "https") || uri.host.isNullOrBlank()) return@runCatching null
        WebSource(citation["title"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { uri.host }, url)
    }.getOrNull()
}.distinctBy { it.url }

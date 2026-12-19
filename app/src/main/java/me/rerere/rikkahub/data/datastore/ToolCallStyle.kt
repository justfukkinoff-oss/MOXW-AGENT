File: ./app/src/main/java/me/rerere/rikkahub/data/datastore/ToolCallStyle.kt

package me.rerere.rikkahub.data.datastore

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.net.URI

/**
 * How tool calls are rendered in chat.
 *
 * [CLASSIC] is the existing timeline / log style and the default, so existing installations that
 * never select a style — and settings saved before this field existed — remain unchanged.
 */
@Serializable
enum class ToolCallStyle {
    /** Timeline / log style. */
    @SerialName("classic")
    CLASSIC,

    /**
     * Compact action chips. Tool-only groups omit the timeline; a group that also
     * contains reasoning retains the timeline and only replaces the tool icon and title.
     */
    @SerialName("capsule")
    CAPSULE,
}

/** Determines which capsule style a tool receives. Null indicates that the classic title and icon should be kept. */
enum class CapsuleToolKind {
    SEARCH,
    READ,
    FETCH,
}

fun capsuleToolKind(toolName: String): CapsuleToolKind? = when (toolName) {
    "search_web" -> CapsuleToolKind.SEARCH
    "scrape_web", "web_extract" -> CapsuleToolKind.READ
    "web_fetch" -> CapsuleToolKind.FETCH
    else -> null
}

/**
 * Short label for a capsule title. Web tools prefer the host; everything else uses
 * the raw argument, truncated to ensure the chip remains on a single line.
 */
fun capsuleArgumentLabel(raw: String?, preferHost: Boolean, max: Int = 42): String? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return null
    val shown = if (preferHost) hostOrOriginal(value) else value
    return if (shown.length > max) shown.take(max - 1) + "…" else shown
}

private fun hostOrOriginal(value: String): String {
    val host = runCatching { URI(value).host }.getOrNull()
        ?.removePrefix("www.")
        ?.takeIf { it.isNotBlank() }
    return host ?: value
}

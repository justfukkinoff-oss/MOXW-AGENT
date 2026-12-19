package me.rerere.rikkahub.data.ai.mcp

sealed class McpStatus {
    data object Idle : McpStatus()
    data object Connecting : McpStatus()
    data object Connected : McpStatus()
    data class Reconnecting(val attempt: Int, val maxAttempts: Int) : McpStatus()

    /**
     * Connection/sync error.
     *
     * @param message Brief summary for inline display in lists
     * @param detail Full error message (including cause chain and stack trace) for expanded viewing and copying; null if no source exception exists
     */
    data class Error(val message: String, val detail: String? = null) : McpStatus() {
        companion object {
            fun from(throwable: Throwable, fallbackMessage: String? = null): Error {
                val summary = throwable.message?.takeIf { it.isNotBlank() }
                    ?: fallbackMessage
                    ?: throwable.javaClass.simpleName
                return Error(message = summary, detail = throwable.stackTraceToString())
            }
        }
    }

    /** The server returned 401, requiring the user to complete OAuth authorization. */
    data object NeedsAuthorization : McpStatus()

    /** OAuth authorization process is underway (waiting for browser callback / token exchange). */
    data object Authorizing : McpStatus()
}

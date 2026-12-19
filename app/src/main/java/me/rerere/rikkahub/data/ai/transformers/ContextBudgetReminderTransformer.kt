package me.rerere.rikkahub.data.ai.transformers

import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessage
import me.rerere.rikkahub.data.ai.ContextBudgetPlanner
import me.rerere.rikkahub.data.datastore.getEffectiveContextLength

/**
 * Context budget reminder injection transformer.
 *
 * When the estimated context usage of the current request reaches the reminder threshold configured for the assistant,
 * a synthetic `<context_reminder>` is injected before the last user message, letting the model know that the context is almost full
 * so it can decide whether to call `compact_context` to proactively compress it.
 *
 * The injection method follows [TimeReminderTransformer] (synthetic user message). It is only active when the assistant has enabled
 * the `compact_context` tool (`Assistant.enableCompactContextTool`) — reminding is meaningless if there are no tools to call.
 *
 * The threshold is **per-assistant** `Assistant.contextBudgetReminderPercent` (percentage of the **effective model window**, default 70%).
 * It is intentionally **lower** than the default automatic compaction threshold (80%): the reminder must arrive before the client's forced compaction,
 * giving the model a chance to decide for itself whether compression is needed; otherwise, at the same threshold, the client would compress first,
 * rendering the reminder redundant.
 *
 * The window is taken from `Settings.getEffectiveContextLength` (the same parser used by automatic compaction and compaction input budget),
 * because it is the single source of truth for the "model window": provider-published metadata (OpenRouter `context_length` / Gemini
 * `inputTokenLimit`), user-explicitly declared token limit, and static `ModelRegistry` entries, acting as fallbacks in order.
 * If the window is still completely unknown, injection is skipped — guessing a window would cause reminders to appear at the wrong time.
 */
object ContextBudgetReminderTransformer : InputMessageTransformer {
    override suspend fun transform(
        ctx: TransformerContext,
        messages: List<UIMessage>,
    ): List<UIMessage> {
        if (!ctx.assistant.enableCompactContextTool) return messages
        // The window comes from the same resolver the automatic compactor uses, so the reminder
        // always fires before the client-side compaction that is supposed to be its fallback.
        val contextLength = ctx.settings.getEffectiveContextLength(ctx.model) ?: return messages
        val reminder = buildContextBudgetReminder(
            messages = messages,
            contextLength = contextLength,
            reminderPercent = ctx.assistant.contextBudgetReminderPercent,
        ) ?: return messages
        return injectContextReminder(messages, reminder)
    }
}

/**
 * Pure function: Estimates the context occupancy of [messages], returning the reminder text if the threshold is reached, or null otherwise.
 * Extracted for unit testing, independent of Android / Compose.
 */
internal fun buildContextBudgetReminder(
    messages: List<UIMessage>,
    contextLength: Int,
    reminderPercent: Int,
): String? {
    val plan = ContextBudgetPlanner.plan(
        messages = messages,
        contextLength = contextLength,
        thresholdPercent = reminderPercent,
    )
    if (!plan.shouldCompact) return null
    val percent = (plan.estimatedInputTokens.toLong() * 100L / contextLength).coerceIn(0L, 100L)
    return buildString {
        append("<context_reminder>")
        append("Context budget: ~")
        append(plan.estimatedInputTokens)
        append(" / ")
        append(contextLength)
        append(" tokens (")
        append(percent)
        append("%) used, at or above the configured reminder threshold (~")
        append(plan.triggerTokens)
        append(" tokens). ")
        append("If you no longer need the exact wording of earlier turns, consider calling ")
        append("compact_context to shrink the context; otherwise continue, but keep replies concise.")
        append("</context_reminder>")
    }
}

/**
 * Pure function: Inserts a synthetic reminder message before the last user message (consistent with the injection method of [TimeReminderTransformer]).
 * Appended to the end if there are no user messages.
 */
internal fun injectContextReminder(messages: List<UIMessage>, reminder: String): List<UIMessage> {
    val reminderMessage = UIMessage.user(reminder).copy(isSynthetic = true)
    val lastUserIndex = messages.indexOfLast { it.role == MessageRole.USER }
    if (lastUserIndex < 0) return messages + reminderMessage
    return messages.toMutableList().apply { add(lastUserIndex, reminderMessage) }
}

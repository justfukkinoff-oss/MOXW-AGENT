package me.rerere.rikkahub.data.datastore

import androidx.annotation.StringRes
import me.rerere.ai.provider.AICORE_PROVIDER_ID
import me.rerere.ai.provider.LLAMACPP_PROVIDER_ID
import me.rerere.ai.provider.LITERT_PROVIDER_ID
import me.rerere.ai.provider.ProviderSetting
import me.rerere.rikkahub.R
import kotlin.uuid.Uuid

/**
 * Categories for the AI provider page. Built-in (pre-configured) providers are classified into Domestic / International / Local,
 * and group titles are displayed on the page.
 * Providers added, imported, or copied from built-in providers by users in the list do not belong to any built-in category
 * and are uniformly classified as [OTHER].
 */
enum class ProviderCategory(@StringRes val titleRes: Int) {
    DOMESTIC(R.string.setting_provider_category_domestic),
    INTERNATIONAL(R.string.setting_provider_category_international),
    LOCAL(R.string.setting_provider_category_local),
    OTHER(R.string.setting_provider_category_other),
}

/**
 * Built-in provider id -> category mapping. The id is the stable identifier of the built-in provider
 * (see [DEFAULT_PROVIDERS] and me.rerere.ai.provider.ProviderSetting).
 * Provider IDs added by users themselves are random, and if not found, they default to [ProviderCategory.OTHER].
 *
 * Classification is based on "model/vendor attribution" rather than "access protocol":
 * - Local: On-device inference (AICore / LiteRT-LM / llama.cpp), no internet connection and no Key required.
 * - Domestic: Domestic vendors (including domestic aggregate gateways).
 * - International: Overseas vendors and global aggregate gateways.
 */
private val BUILT_IN_PROVIDER_CATEGORY: Map<Uuid, ProviderCategory> = buildMap {
    // Local (On-device)
    put(AICORE_PROVIDER_ID, ProviderCategory.LOCAL)
    put(LITERT_PROVIDER_ID, ProviderCategory.LOCAL)
    put(LLAMACPP_PROVIDER_ID, ProviderCategory.LOCAL)

    // Domestic
    put(Uuid.parse("56a94d29-c88b-41c5-8e09-38a7612d6cf8"), ProviderCategory.DOMESTIC) // SiliconFlow
    put(Uuid.parse("f099ad5b-ef03-446d-8e78-7e36787f780b"), ProviderCategory.DOMESTIC) // DeepSeek
    put(Uuid.parse("d6c4d8c6-3f62-4ca9-a6f3-7ade6b15ecc3"), ProviderCategory.DOMESTIC) // Moonshot AI
    put(Uuid.parse("f76cae46-069a-4334-ab8e-224e4979e58c"), ProviderCategory.DOMESTIC) // Alibaba Cloud Bailian
    put(Uuid.parse("3dfd6f9b-f9d9-417f-80c1-ff8d77184191"), ProviderCategory.DOMESTIC) // Volcano Engine
    put(Uuid.parse("3bc40dc1-b11a-46fa-863b-6306971223be"), ProviderCategory.DOMESTIC) // Zhipu AI Open Platform
    put(Uuid.parse("f4f8870e-82d3-495b-9b64-d58e508b3b2c"), ProviderCategory.DOMESTIC) // StepFun
    put(Uuid.parse("ef5d149b-8e34-404b-818c-6ec242e5c3c5"), ProviderCategory.DOMESTIC) // Tencent Hunyuan
    put(Uuid.parse("a2bafe83-eaf8-47bf-a8c7-3dd82d89f637"), ProviderCategory.DOMESTIC) // MIMO
    put(Uuid.parse("b4deabea-20fb-4101-a74c-65679c7e4754"), ProviderCategory.DOMESTIC) // MiniMax (anthropic/v1 - minimaxi)
    put(Uuid.parse("b55716c7-e465-4666-a788-4243aab13fb3"), ProviderCategory.DOMESTIC) // MiniMax (anthropic/v1 - minimax.io)
    put(Uuid.parse("da93779f-3956-48cc-82ef-67bb482eaaf7"), ProviderCategory.DOMESTIC) // 302.AI

    // International
    put(Uuid.parse("a8d2d463-e8c0-41f2-b89e-f5eb8e716cce"), ProviderCategory.INTERNATIONAL) // RikkaHub
    put(Uuid.parse("1eeea727-9ee5-4cae-93e6-6fb01a4d051e"), ProviderCategory.INTERNATIONAL) // OpenAI
    put(DEFAULT_CODEX_PROVIDER_ID, ProviderCategory.INTERNATIONAL) // Codex
    put(DEFAULT_GROK_PROVIDER_ID, ProviderCategory.INTERNATIONAL) // Grok
    put(DEFAULT_GEMINI_OAUTH_PROVIDER_ID, ProviderCategory.INTERNATIONAL) // Gemini OAuth
    put(Uuid.parse("6ab18148-c138-4394-a46f-1cd8c8ceaa6d"), ProviderCategory.INTERNATIONAL) // Gemini
    put(Uuid.parse("d5734028-d39b-4d41-9841-fd648d65440e"), ProviderCategory.INTERNATIONAL) // OpenRouter
    put(Uuid.parse("386e0f29-8228-4512-affe-8fd8add82d88"), ProviderCategory.INTERNATIONAL) // Vercel AI Gateway
    put(Uuid.parse("ff3cde7e-0f65-43d7-8fb2-6475c99f5990"), ProviderCategory.INTERNATIONAL) // xAI
}

/** The category to which the provider belongs; non-built-in (user-created/imported) providers are always [ProviderCategory.OTHER]. */
fun ProviderSetting.category(): ProviderCategory =
    BUILT_IN_PROVIDER_CATEGORY[id] ?: ProviderCategory.OTHER

/**
 * Upstream sponsored built-in providers removed from [DEFAULT_PROVIDERS] (entries with rebate/affiliate links).
 * They will no longer appear for new installations; existing users will have a one-time cleanup performed by PreferencesStore (only deleting rows that have not been modified).
 */
val REMOVED_SPONSORED_PROVIDER_IDS: Set<Uuid> = setOf(
    Uuid.parse("1b1395ed-b702-4aeb-8bc1-b681c4456953"), // AiHubMix
    Uuid.parse("2a05506f-3a59-450a-a493-33a82bc85a81"), // APIMart
    Uuid.parse("da020a90-f7b3-4c29-b90e-c511a0630630"), // Xiaoma Computing
    Uuid.parse("aecf04fd-cb5c-4582-aed2-e8bf393923fd"), // Suixiang AI Gateway
    Uuid.parse("afbc54ad-807e-4455-9594-7d7a546356ad"), // MaruCode
    Uuid.parse("53027b08-1b58-43d5-90ed-29173203e3d8"), // AckAI
    Uuid.parse("4da09554-8844-4cc8-a4a9-fe1b2515e91b"), // UnifyLLM
)

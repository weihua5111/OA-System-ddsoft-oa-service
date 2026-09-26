package org.flowengine.studio.domain.ai;

/**
 * AI 协议类型。
 *
 * OPENAI_COMPATIBLE 同时覆盖 GPT、Ollama 及遵循 OpenAI Chat Completions 协议的本地服务。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public enum AiProviderType {
    OPENAI_COMPATIBLE,
    ANTHROPIC
}

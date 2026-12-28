package org.flowengine.studio.domain.ai.generation;

import java.util.Locale;

/**
 * Studio AI 生成意图（与 studio_ai_generation.intent 列取值一致）。
 * 20261227-chenweihua STUDIO-AI-08
 */
public enum GenerationIntent {
    CREATE_PROJECT,
    CREATE_PAGE,
    EDIT_PAGE,
    REPAIR,
    CLONE_IMAGE,
    CLONE_URL;

    /** 宽容解析：空值返回 null，非法值抛 IllegalArgumentException（由调用方转成 400）。 */
    public static GenerationIntent parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return GenerationIntent.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }
}

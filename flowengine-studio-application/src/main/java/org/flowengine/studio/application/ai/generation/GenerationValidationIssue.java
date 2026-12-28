package org.flowengine.studio.application.ai.generation;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 单条校验问题（validation / repair 事件的 errors 元素）。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
public record GenerationValidationIssue(String path, String code, String message, String hint) {

    public static GenerationValidationIssue of(String path, String code, String message) {
        return new GenerationValidationIssue(path, code, message, null);
    }

    public static GenerationValidationIssue of(String path, String code, String message, String hint) {
        return new GenerationValidationIssue(path, code, message, hint);
    }

    /** 事件载荷：固定四键 path / code / message / hint（hint 可为 null）。 */
    public Map<String, Object> toPayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("path", path);
        payload.put("code", code);
        payload.put("message", message);
        payload.put("hint", hint);
        return payload;
    }
}

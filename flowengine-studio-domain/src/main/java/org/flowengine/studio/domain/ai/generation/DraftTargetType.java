package org.flowengine.studio.domain.ai.generation;

import java.util.Locale;

/**
 * 草稿应用目标类型：
 * <ul>
 *   <li>{@link #PAGE_PATCH}：既有页面补丁（默认，兼容 AI-08 及更早草稿）；</li>
 *   <li>{@link #NEW_PAGE}：在指定项目下新建页面并写入文档；</li>
 *   <li>{@link #NEW_PROJECT}：新建项目（含默认画布与页面）并写入文档。</li>
 * </ul>
 * 20261227-chenweihua STUDIO-AI-09 WP1
 */
public enum DraftTargetType {

    PAGE_PATCH,
    NEW_PAGE,
    NEW_PROJECT;

    public static DraftTargetType parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (DraftTargetType type : values()) {
            if (type.name().equals(normalized)) {
                return type;
            }
        }
        throw new IllegalArgumentException("不支持的草稿目标类型: " + raw);
    }

    public static DraftTargetType fromStored(String raw) {
        if (raw == null || raw.isBlank()) {
            return PAGE_PATCH;
        }
        try {
            return DraftTargetType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return PAGE_PATCH;
        }
    }
}

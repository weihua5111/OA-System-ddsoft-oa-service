package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * STUDIO-AI-11：确定性归一化记录（例如 AUTO_LAYOUT_CHILD_XY_STRIPPED / PROP_UNKNOWN_STRIPPED）。
 * <p>归一化只做安全、可复现的剥离，不做任何越权修复；记录会同时反映到问题列表（warning），不静默丢弃。
 * 20261227-chenweihua
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StudioAiNormalization(String code, String path, String message) {

    public static final String TYPE_CANONICALIZED = "TYPE_CANONICALIZED";
    public static final String PROP_UNKNOWN_STRIPPED = "PROP_UNKNOWN_STRIPPED";
    public static final String AUTO_LAYOUT_CHILD_XY_STRIPPED = "AUTO_LAYOUT_CHILD_XY_STRIPPED";
}

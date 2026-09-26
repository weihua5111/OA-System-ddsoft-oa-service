package org.flowengine.studio.application.dto;

import lombok.Data;
import org.flowengine.studio.domain.ai.AiProviderType;

/**
 * 管理端可见的供应商摘要；永不包含 apiKey。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
@Data
public class StudioAiProviderView {
    private String id;
    private String name;
    private AiProviderType type;
    private String baseUrl;
    private String model;
    private boolean enabled;
    private int timeoutSeconds;
    private int maxOutputTokens;
    private int maxConcurrent;
    private boolean apiKeyConfigured;
    private boolean envDefault;
}

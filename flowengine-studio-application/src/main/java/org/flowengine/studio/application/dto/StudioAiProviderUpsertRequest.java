package org.flowengine.studio.application.dto;

import lombok.Data;

/**
 * Studio AI 供应商管理写入 DTO。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
@Data
public class StudioAiProviderUpsertRequest {
    private String id;
    private String name;
    /** OPENAI_COMPATIBLE | ANTHROPIC */
    private String providerType;
    private String baseUrl;
    private String model;
    /** 明文 Key；更新时留空表示不改密钥 */
    private String apiKey;
    private Boolean enabled;
    private Integer timeoutSeconds;
    private Integer maxOutputTokens;
    private Integer maxConcurrent;
}

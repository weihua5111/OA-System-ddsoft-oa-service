package org.flowengine.studio.application.dto;

import lombok.Data;

/**
 * Studio AI 生成请求 DTO。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
@Data
public class StudioAiGenerateRequest {
    /** UI_GENERATION | COPYWRITING */
    private String taskType;
    /** PAGE | LAYOUT；仅 UI 任务使用 */
    private String uiMode;
    /** 目标页面ID（可选）；UI 生成传入时自动保存草稿并返回差异预览 */
    private Long pageId;
    private String prompt;
    private String pageContext;
    private String selectionContext;
    private String providerId;
    private Integer maxOutputTokens;
}

package org.flowengine.answer.application.dto;

import lombok.Data;

import java.util.List;

/**
 * 编辑问题入参命令。
 * 20261126-chenweihua：只承载允许编辑的字段（title/content/categoryId/tags），
 * 与 QuestionRepository.updateContent 的列口径一致——悬赏/采纳/计数不在此通道改动。
 * 附件列不在 updateContent 契约内，发布后不可经本命令变更（Task 6 裁决，见报告）。
 */
@Data
public class QuestionUpdateCmd {

    /** 问题标题（非空，≤200 字） */
    private String title;

    /** 问题正文（富文本 HTML） */
    private String content;

    /** 所属分类 ID（必须存在且启用） */
    private Long categoryId;

    /** 标签名列表（null 表示不动标签；非 null 全量重建，≤5 个、每个≤20 字） */
    private List<String> tags;
}

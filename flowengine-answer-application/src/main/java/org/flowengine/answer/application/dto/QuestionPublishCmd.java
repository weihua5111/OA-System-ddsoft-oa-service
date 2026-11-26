package org.flowengine.answer.application.dto;

import lombok.Data;

/**
 * 20261126-chenweihua
 * 提问入参命令——骨架，Task 6 按设计书 §4 补全（tagIds/attachments/bounty 等）与校验。
 * 应用层 DTO 不承载表映射注解，落库形态由 infrastructure 侧 PO 负责。
 */
@Data
public class QuestionPublishCmd {

    /** 问题标题（≤200 字，Task 6 补长度校验） */
    private String title;

    /** 问题正文（富文本 HTML，Task 6 补 XSS 清洗与纯文本抽取） */
    private String content;

    /** 所属分类 ID（qa_category.id） */
    private Long categoryId;
}
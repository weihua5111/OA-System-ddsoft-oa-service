package org.flowengine.answer.application.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 问题详情 VO。
 * 20261126-chenweihua：照 Task 13 前端契约 QuestionDetailVO extends QuestionVO，
 * 追加富文本正文与解析后的附件列表（attachments JSON 串→List&lt;AttachmentVO&gt;）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class QuestionDetailVO extends QuestionVO {

    /** 富文本 HTML 原文 */
    private String content;

    /** 附件列表（JSON 解析产物，空态为空列表不为 null） */
    private List<AttachmentVO> attachments;
}

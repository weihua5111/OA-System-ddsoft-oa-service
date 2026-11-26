package org.flowengine.answer.application.dto;

import lombok.Data;

import java.util.List;

/**
 * 回答 VO（前后端契约，设计书 §5.3）。
 * 20261126-chenweihua：Task 7——id/questionId/authorId 一律 String（write-numbers-as-strings 口径）；
 * isAccepted/isLiked 为 boolean 直出，createTime 格式化 yyyy-MM-dd HH:mm:ss；
 * attachments 由 JSON 数组字符串解析为列表，解析失败回空列表（可读性优先）。
 */
@Data
public class AnswerVO {

    /** 回答 ID（String 承载） */
    private String id;

    /** 所属问题 ID（String 承载） */
    private String questionId;

    /**
     * 所属问题标题（可空）。
     * 20261126-chenweihua：Task 10 补——「我的回答」页（GET /answer/question/my?type=answer）
     * 需要展示问题标题，批量回查组装；详情页回答分页（pageByQuestion）不填本字段（标题已在详情头）。
     */
    private String questionTitle;

    /** 回答正文（富文本 HTML 原文） */
    private String content;

    /** 回答者 ID（String 承载） */
    private String authorId;

    /** 回答者姓名（nickName 优先，批量组装禁 N+1） */
    private String authorName;

    /** 点赞数 */
    private int likeCount;

    /** 是否被采纳（Boolean 承载保证 JSON 键为 isAccepted，同 QuestionVO.isLiked 口径） */
    private Boolean isAccepted = false;

    /** 当前查看者是否已赞（未登录恒 false） */
    private Boolean isLiked = false;

    /** 附件列表 */
    private List<AttachmentVO> attachments;

    /** 创建时间 yyyy-MM-dd HH:mm:ss */
    private String createTime;
}

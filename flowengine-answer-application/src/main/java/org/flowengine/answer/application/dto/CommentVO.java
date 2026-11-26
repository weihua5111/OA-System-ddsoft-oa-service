package org.flowengine.answer.application.dto;

import lombok.Data;

/**
 * 评论 VO（前后端契约，设计书 §5.3）。
 * 20261126-chenweihua：Task 8——id/targetId/authorId/replyToId 一律 String（write-numbers-as-strings 口径）；
 * authorName/replyToName 批量组装禁 N+1；createTime 格式化 yyyy-MM-dd HH:mm:ss。
 */
@Data
public class CommentVO {

    /** 评论 ID（String 承载） */
    private String id;

    /** 目标类型：question / answer */
    private String targetType;

    /** 目标 ID（String 承载） */
    private String targetId;

    /** 评论内容（纯文本） */
    private String content;

    /** 评论者 ID（String 承载） */
    private String authorId;

    /** 评论者姓名（nickName 优先，批量组装禁 N+1） */
    private String authorName;

    /** 被回复评论 ID（String 承载，可空） */
    private String replyToId;

    /** 被回复评论作者姓名（可空；被回复评论已删时为空） */
    private String replyToName;

    /** 创建时间 yyyy-MM-dd HH:mm:ss */
    private String createTime;
}

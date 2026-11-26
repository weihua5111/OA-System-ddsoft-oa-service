package org.flowengine.answer.application.dto;

import lombok.Data;

/**
 * 邀请 VO（我收到的邀请，前后端契约）。
 * 20261126-chenweihua：Task 8——id/questionId 一律 String（write-numbers-as-strings 口径）；
 * questionTitle/inviterName 批量组装禁 N+1；status 透传 pending/answered；
 * createTime 格式化 yyyy-MM-dd HH:mm:ss。
 */
@Data
public class InviteVO {

    /** 邀请 ID（String 承载） */
    private String id;

    /** 问题 ID（String 承载，前端点击跳详情） */
    private String questionId;

    /** 问题标题（批量回查组装；问题已删时为空） */
    private String questionTitle;

    /** 邀请人姓名（nickName 优先，批量组装禁 N+1） */
    private String inviterName;

    /** pending（待回答）/ answered（已回答） */
    private String status;

    /** 创建时间 yyyy-MM-dd HH:mm:ss */
    private String createTime;
}

package org.flowengine.crm.application.cmd;

import lombok.Data;

/**
 * 发表任务评论入参。
 * 20261123-chenweihua：评论人 / 时间 / 标志位由服务端生成，前端只报内容与可选的父级、附件。
 */
@Data
public class TaskCommentCmd {

    /** 父级评论 ID（回复某条时传）；服务端归一到一级评论，不允许三级 */
    private Long replyId;

    /** 评论正文（必填，≤500 字） */
    private String content;

    /** 评论附件 JSON 数组文本 [{name,url}]，可空 */
    private String fileUrls;
}
package org.flowengine.answer.application.dto;

import lombok.Data;

/**
 * 评论入参命令（发布追问）。
 * 20261126-chenweihua：Task 8 按 brief——targetId/replyToId 以 String 承载（前端雪花 id 防精度丢失），
 * 应用层解析为 Long；targetType 白名单 question/answer；content 纯文本非空≤1000。
 * 校验（目标存在且未关闭、回复目标存在）在应用服务手写 if + ServiceException。
 */
@Data
public class CommentPublishCmd {

    /** 目标类型：question / answer（白名单校验） */
    private String targetType;

    /** 目标 ID（String 承载，必填且须可解析为 Long） */
    private String targetId;

    /** 评论内容（纯文本，非空且≤1000 字） */
    private String content;

    /** 被回复评论 ID（String 承载，可空；非空时校验存在性） */
    private String replyToId;
}

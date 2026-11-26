package org.flowengine.answer.application.dto;

import lombok.Data;

import java.util.List;

/**
 * 回答入参命令（发布/编辑共用）。
 * 20261126-chenweihua：Task 7 按 brief——questionId 以 String 承载（前端雪花 id 防精度丢失），
 * 应用层解析为 Long；编辑时 questionId 忽略（回答不允许挪问题）。
 * 校验（问题存在且未关闭、正文非空）在应用服务手写 if + ServiceException。
 */
@Data
public class AnswerPublishCmd {

    /** 所属问题 ID（String 承载，发布时必填且须可解析为 Long） */
    private String questionId;

    /** 回答正文（富文本 HTML，服务端去标签抽纯文本供检索） */
    private String content;

    /** 附件列表（可空；序列化为 JSON 数组字符串落 attachments 列） */
    private List<AttachmentVO> attachments;
}

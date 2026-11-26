package org.flowengine.answer.application.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 提问入参命令。
 * 20261126-chenweihua：Task 6 按设计书 §4 补全 tags/attachments/bounty 字段；
 * 校验（标题≤200、标签≤5 每个≤20 字、悬赏截止晚于当前）在应用服务手写 if + ServiceException。
 * 应用层 DTO 不承载表映射注解，落库形态由 infrastructure 侧 PO 负责。
 */
@Data
public class QuestionPublishCmd {

    /** 问题标题（非空，≤200 字） */
    private String title;

    /** 问题正文（富文本 HTML，服务端去标签抽纯文本供检索） */
    private String content;

    /** 所属分类 ID（qa_category.id，必须存在且启用） */
    private Long categoryId;

    /** 标签名列表（可空；服务端 trim/去重，≤5 个、每个≤20 字） */
    private List<String> tags;

    /** 附件列表（可空；序列化为 JSON 数组字符串落 attachments 列） */
    private List<AttachmentVO> attachments;

    /** 悬赏积分（可空；>0 时冻结提问者积分，bountyDeadline 必填） */
    private Integer bountyPoints;

    /** 悬赏截止时间（可空；设悬赏时必须晚于当前时间） */
    private LocalDateTime bountyDeadline;
}

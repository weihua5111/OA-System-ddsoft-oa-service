package org.flowengine.answer.domain.entity;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 问答评论（纯文本追问）。
 * 20261126-chenweihua：纯 POJO，字段与 qa_comment 迁移列一一对应；
 * target_type=question/answer 双目标多态，reply_to_id 预留楼中楼（当前平铺展示）。
 */
@Data
public class QaComment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** question / answer，见 TargetType */
    private String targetType;

    private Long targetId;

    /** 纯文本，varchar(1000) */
    private String content;

    private Long authorId;

    /** 被回复评论 id，可空 */
    private Long replyToId;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}

package org.flowengine.answer.domain.entity;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 问答回答。
 * 20261126-chenweihua：纯 POJO，字段与 qa_answer 迁移列一一对应；
 * attachments 为 String 存 JSON 数组；is_accepted char(1)（0 否 / 1 是），
 * 采纳排序（is_accepted DESC, like_count DESC, create_time ASC）由仓储实现承担。
 */
@Data
public class QaAnswer implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long questionId;

    /** 富文本 HTML 原文 */
    private String content;

    /** 去标签纯文本 */
    private String contentText;

    private Long authorId;

    private Integer likeCount;

    /** 是否被采纳 char(1)：0 否 / 1 是 */
    private String isAccepted;

    /** 附件 JSON 数组字符串 */
    private String attachments;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}

package org.flowengine.answer.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261126-chenweihua
 * 问答回答持久化对象（qa_answer）——字段与 V20261126_01 迁移列一一对应。
 * attachments 为 text 列原样存取的 JSON 数组字符串；is_accepted char(1)（0 否 / 1 是）。
 */
@Data
@Accessors(chain = true)
@TableName("qa_answer")
public class QaAnswerPO {

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private Long questionId;

    /** 富文本 HTML 原文（text） */
    private String content;

    /** 去标签纯文本（text） */
    private String contentText;

    private Long authorId;

    private Integer likeCount;

    /** 是否被采纳 char(1)：0 否 / 1 是 */
    private String isAccepted;

    /** 附件 JSON 数组字符串（text） */
    private String attachments;

    private String tenantId;

    /** 逻辑删除标记 char(1)：0 存在 / 1 删除 */
    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}

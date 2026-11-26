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
 * 问答问题持久化对象（qa_question）——字段与 V20261126_01 迁移列一一对应。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 *
 * <p>规范 §5.7：主键用雪花 ID（@TableId(type = IdType.ASSIGN_ID)）；
 * id 序列化为字符串防前端 JS Number 精度丢失（雪花 19 位 &gt; 2^53）。
 * attachments 为 text 列原样存取的 JSON 数组字符串，PO 层不解析。
 */
@Data
@Accessors(chain = true)
@TableName("qa_question")
public class QaQuestionPO {

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String title;

    /** 富文本 HTML 原文（text） */
    private String content;

    /** 去标签纯文本，供 ILIKE 检索（text） */
    private String contentText;

    private Long categoryId;

    private Long authorId;

    /** open/resolved/closed */
    private String status;

    private Integer viewCount;

    private Integer answerCount;

    private Integer likeCount;

    private Integer collectCount;

    private Integer bountyPoints;

    /** none/active/settled/refunded */
    private String bountyStatus;

    private LocalDateTime bountyDeadline;

    private Long acceptedAnswerId;

    /** 置顶 char(1)：0 否 / 1 是 */
    private String isTop;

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

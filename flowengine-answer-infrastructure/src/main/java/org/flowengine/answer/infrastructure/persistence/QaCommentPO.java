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
 * 问答评论持久化对象（qa_comment）——字段与 V20261126_01 迁移列一一对应。
 * target_type=question/answer 双目标多态；reply_to_id 预留楼中楼（当前平铺展示）。
 */
@Data
@Accessors(chain = true)
@TableName("qa_comment")
public class QaCommentPO {

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** question / answer */
    private String targetType;

    private Long targetId;

    /** 纯文本 varchar(1000) */
    private String content;

    private Long authorId;

    /** 被回复评论 id，可空 */
    private Long replyToId;

    private String tenantId;

    /** 逻辑删除标记 char(1)：0 存在 / 1 删除 */
    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}

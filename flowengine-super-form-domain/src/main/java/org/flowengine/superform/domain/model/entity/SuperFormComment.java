package org.flowengine.superform.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 超级表单实例评论实体
 * <p>
 * 20261108-chenweihua：新增评论——内容 + @人员 + 附件 + 标签。
 * 表结构见 script/ddl/postgresql/migrations/V20261108_03__super_form_collab_extend.sql。
 */
@Data
@Accessors(chain = true)
@TableName("super_form_comment")
public class SuperFormComment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 超级表单实例ID */
    private Long instanceId;

    /** 评论正文 */
    private String content;

    /** @人员用户ID（逗号分隔） */
    private String mentionIds;

    /** @人员姓名（逗号分隔） */
    private String mentionNames;

    /** 附件 JSON 数组：[{name,url,size}] */
    private String attachments;

    /** 评论标签（取配置里的评论标签） */
    private String tag;

    /** 评论人用户ID */
    private String createBy;

    /** 评论人姓名 */
    private String createName;

    /** 评论时间 */
    private LocalDateTime createTime;

    /** 逻辑删除标志（0存在 1删除） */
    private String delFlag;
}

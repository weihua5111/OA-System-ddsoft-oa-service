package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * CRM 任务评论持久化对象（fe_crm_task_comment）。
 * 规范 §1.1：表映射注解只允许出现在 infrastructure 侧 PO；
 * 规范 §1.7：雪花主键 + LambdaQueryWrapper，零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_task_comment", autoResultMap = true)
public class FeCrmTaskCommentPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long taskId;

    /** 父级（一级）评论 ID；一级评论为 null */
    private Long replyId;

    private Long userId;

    private String userName;

    private String content;

    /** 评论附件 JSON 数组文本（text 列，非 jsonb，无需 TypeHandler） */
    private String fileUrls;

    private String topFlag;

    private String eliteFlag;

    private String isAcception;

    private String delFlag;

    private String tenantId;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    private Long updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
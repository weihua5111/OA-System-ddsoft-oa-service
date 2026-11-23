package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.time.LocalDateTime;

/**
 * 20261026-chenweihua
 * CRM 任务持久化对象（fe_crm_task）。
 * 规范 §1.1：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 *
 * <p>规范 §1.7：主键用雪花 ID（@TableId(type = IdType.ASSIGN_ID)）；
 * 条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_crm_task")
public class FeCrmTaskPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String taskNo;

    private String title;

    private String taskType;

    private String bizType;

    private Long bizId;

    private String bizName;

    private String status;

    private LocalDateTime startTime;

    private LocalDateTime deadline;

    private LocalDateTime finishTime;

    private String content;

    private String result;

    private Long creatorId;

    private String creatorName;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

    private String remark;

    /** 20261123-chenweihua：紧要程度（原型文案）：重要 / 普通 / 重要且紧急 */
    private String priority;

    /**
     * 20261123-chenweihua：参与人员 jsonb 列 [{userId,name}]。
     * jsonb 列必须标注 JsonbTypeHandler（同 attachments，varchar 参数会被 PostgreSQL 拒绝）。
     */
    @TableField(value = "participants", typeHandler = JsonbTypeHandler.class)
    private String participants;

    /** 20261123-chenweihua：任务提醒时机（原型文案）：准时 / 提前 / 延后 */
    private String remindType;

    /** 20261123-chenweihua：提醒方式（原型文案）：系统消息 / 邮件通知 / 短信通知 */
    private String remindWay;

    /**
     * 20261123-chenweihua：相关附件 jsonb 列。
     * jsonb 列必须标注 JsonbTypeHandler —— MyBatis 默认 setString 绑定参数，
     * PostgreSQL 的 jsonb 列不接受 varchar 参数，会直接报类型不匹配。
     */
    @TableField(value = "attachments", typeHandler = JsonbTypeHandler.class)
    private String attachments;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    private Long updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}

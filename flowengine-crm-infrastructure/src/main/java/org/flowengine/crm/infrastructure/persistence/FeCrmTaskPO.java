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

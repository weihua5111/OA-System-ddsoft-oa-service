package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskAudit;

/**
 * 任务提交审计持久化实体（collab_task_submit_audit，B-P1-02）
 *
 * <p>执行人提交完成申请时自动校验前置任务与必填交付物，留痕快照与轨迹。
 *
 */
@Data
@TableName("collab_task_submit_audit")
public class CollabTaskAuditPO implements CollabTaskAudit, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long taskId;

    /** 提交说明(交付说明) */
    private String submitNote;

    /** 交付物清单(JSON数组) */
    private String deliverableList;

    /** 校验结果 0待校验 1通过 2未通过 */
    private Integer checkResult;

    /** 校验明细(未满足项说明) */
    private String checkDetail;

    /** 提交时全字段快照(JSON) */
    private String snapshot;

    /** 审批轨迹(JSON数组) */
    private String auditTrajectory;

    private Long submitterId;

    private String submitterName;

    private LocalDateTime submitTime;
}
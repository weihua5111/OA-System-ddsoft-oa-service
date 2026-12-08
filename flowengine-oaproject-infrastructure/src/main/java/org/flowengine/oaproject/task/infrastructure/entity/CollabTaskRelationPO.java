package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskRelation;

/**
 * 关联单据持久化实体（collab_task_relation，B-P4-03）
 *
 * <p>承载任务间关联与外部单据关联两种维度：
 * target_type=task 时用 target_task_id；target_type=external 时用 external_no/external_type。
 *
 */
@Data
@TableName("collab_task_relation")
public class CollabTaskRelationPO implements CollabTaskRelation, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 当前任务ID */
    private Long taskId;

    /** 关联任务ID（target_type=task） */
    private Long targetTaskId;

    /** 目标类型 task/external */
    private String targetType;

    /** 外部单据号 */
    private String externalNo;

    /** 外部单据类型（合同/采购/...） */
    private String externalType;

    /** 关联类型 preceding/succeeding/blocking/reference/similar */
    private String relationType;

    /** 备注 */
    private String remark;

    private Long createBy;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;
}
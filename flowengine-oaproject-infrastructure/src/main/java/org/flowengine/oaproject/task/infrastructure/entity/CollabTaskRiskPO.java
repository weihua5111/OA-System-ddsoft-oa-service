package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskRisk;

/**
 * 任务风险事件持久化实体（collab_task_risk，B-P2-01）
 *
 * <p>风险类型 risk_type：overdue逾期 / lagging滞后 / stale久未更新 / blocking阻塞；
 * 状态 status：0待处理 / 1已督办 / 2已解决。
 *
 */
@Data
@TableName("collab_task_risk")
public class CollabTaskRiskPO implements CollabTaskRisk, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关联任务ID */
    private Long taskId;

    /** 任务标题快照 */
    private String taskTitle;

    /** 根任务ID（便于按根聚合督办/下钻） */
    private Long rootId;

    /** 风险类型 overdue/lagging/stale/blocking */
    private String riskType;

    /** 风险等级 1低/2中/3高 */
    private Integer riskLevel;

    /** 风险描述 */
    private String description;

    /** 状态 0待处理/1已督办/2已解决 */
    private Integer status;

    /** 逾期/滞后天数 */
    private Integer overdueDays;

    /** 最近扫描发现时间 */
    private LocalDateTime scanTime;

    /** 督办人 */
    private Long urgeBy;

    /** 督办人姓名 */
    private String urgeName;

    /** 督办意见 */
    private String urgeComment;

    /** 督办时间 */
    private LocalDateTime urgeTime;

    /** 解决人 */
    private Long solveBy;

    /** 解决时间 */
    private LocalDateTime solveTime;

    /** 创建人 */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 软删标记 0存在/1删除 */
    private Integer delFlag;
}
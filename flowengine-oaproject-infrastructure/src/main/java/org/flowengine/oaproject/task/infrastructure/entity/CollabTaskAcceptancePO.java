package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskAcceptance;

/**
 * 任务验收单持久化实体（collab_task_acceptance，B-P1-01）
 *
 * <p>result：0=待验收 1=通过 2=驳回；mode：single/counter/level；
 * pass_count 累计通过人数，需达到 required_count 才视为通过（会签/逐级）。
 *
 */
@Data
@TableName("collab_task_acceptance")
public class CollabTaskAcceptancePO implements CollabTaskAcceptance, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long taskId;

    /** 验收方式 single/counter/level */
    private String mode;

    /** 验收项清单(JSON数组) */
    private String acceptanceItems;

    /** 0待验收 1通过 2驳回 */
    private Integer result;

    /** 质量评分 0-100 */
    private Integer score;

    /** 验收评语/驳回原因 */
    private String comment;

    private Long approverId;

    private String approverName;

    /** 已通过人数 */
    private Integer passCount;

    /** 需通过人数 */
    private Integer requiredCount;

    private LocalDateTime approveTime;

    private Long createBy;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
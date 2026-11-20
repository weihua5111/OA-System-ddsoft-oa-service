package org.flowengine.oaproject.task.infrastructure.ct.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * ct_risk 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_risk")
public class CtRiskPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 任务ID */
    private Long taskId;

    /** 风险类型 */
    private String riskType;

    /** 风险等级 */
    private Integer riskLevel;

    /** 状态 */
    private Integer status;

    /** 逾期天数 */
    private Integer overdueDays;

    /** 扫描时间 */
    private LocalDateTime scanTime;

    /** 督办人 */
    private Long urgeBy;

    /** 督办意见 */
    private String urgeComment;

    /** 督办时间 */
    private LocalDateTime urgeTime;

    /** 处理人 */
    private Long solveBy;

    /** 处理时间 */
    private LocalDateTime solveTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 租户ID */
    private String tenantId;
}

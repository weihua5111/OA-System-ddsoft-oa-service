package org.flowengine.oaproject.task.infrastructure.ct.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * ct_worklog 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_worklog")
public class CtWorklogPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 任务ID */
    private Long taskId;

    /** 用户ID */
    private Long userId;

    /** 工作日期 */
    private LocalDate workDate;

    /** 工时（小数） */
    private BigDecimal hours;

    /** 剩余工时（TAPD 进度公式） */
    private BigDecimal remainingHours;

    /** 内容 */
    private String content;

    /** 状态 */
    private Integer status;

    /** 审批人ID */
    private Long auditUserId;

    /** 审批意见 */
    private String auditComment;

    /** 审批时间 */
    private LocalDateTime auditTime;

    /** 创建人 */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private Long updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除 0存在/1删除 */
    @TableLogic
    private Integer delFlag;

    /** 租户ID */
    private String tenantId;
}

package org.flowengine.oaproject.task.infrastructure.ct.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

/**
 * ct_acceptance 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_acceptance", autoResultMap = true)
public class CtAcceptancePO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 任务ID */
    private Long taskId;

    /** 验收模式 single/counter/level */
    private String mode;

    /** 审批提供方 internal/external */
    private String provider;

    /** 外部流程实例号 */
    private String externalInstanceId;

    /** 验收项（jsonb） */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String acceptanceItems;

    /** 结果 */
    private Integer result;

    /** 评分 */
    private Integer score;

    /** 意见 */
    private String comment;

    /** 审批人ID */
    private Long approverId;

    /** 通过数 */
    private Integer passCount;

    /** 需通过数 */
    private Integer requiredCount;

    /** 审批时间 */
    private LocalDateTime approveTime;

    /** 创建人 */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 租户ID */
    private String tenantId;
}

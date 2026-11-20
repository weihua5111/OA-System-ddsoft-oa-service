package org.flowengine.oaproject.task.infrastructure.ct.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * ct_automation_log 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_automation_log")
public class CtAutomationLogPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 规则ID */
    private Long ruleId;

    /** 任务ID */
    private Long taskId;

    /** 触发类型 */
    private String triggerType;

    /** 结果 */
    private String result;

    /** 执行明细 */
    private String detail;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 租户ID */
    private String tenantId;
}

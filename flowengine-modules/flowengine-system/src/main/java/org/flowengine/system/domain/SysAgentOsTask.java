package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableField;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

/** Agent OS 任务。 */
@Data
@TableName(value = "sys_agent_os_task", autoResultMap = true)
public class SysAgentOsTask implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "task_id", type = IdType.AUTO)
    private Long taskId;
    private String tenantId;
    private String taskType;
    private String intent;
    private String goal;
    private String status;
    private Integer planVersion;
    private Integer maxSteps;
    @TableField(typeHandler = JsonbTypeHandler.class) private String graphJson;
    @TableField(typeHandler = JsonbTypeHandler.class) private String resultJson;
    private String escalation;
    private Long createdBy;
    private String correlationId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer tokenBudget;
    private Integer tokensUsed;
    private java.math.BigDecimal costBudget;
    private java.math.BigDecimal costUsed;
    private Long timeBudgetMs;
    private LocalDateTime startedAt;
    private LocalDateTime deadlineAt;
    private String budgetStatus;
    private Boolean degraded;
}

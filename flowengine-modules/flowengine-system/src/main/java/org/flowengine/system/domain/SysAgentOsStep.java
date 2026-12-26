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

/** Agent OS 步骤与 Span。 */
@Data
@TableName(value = "sys_agent_os_step", autoResultMap = true)
public class SysAgentOsStep implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "step_id", type = IdType.AUTO)
    private Long stepId;
    private Long taskId;
    private String tenantId;
    private String stepKey;
    private String title;
    private String action;
    @TableField(typeHandler = JsonbTypeHandler.class) private String dependsOn;
    private String status;
    private Integer attempt;
    private Integer maxAttempts;
    @TableField(typeHandler = JsonbTypeHandler.class) private String inputJson;
    @TableField(typeHandler = JsonbTypeHandler.class) private String outputJson;
    @TableField(typeHandler = JsonbTypeHandler.class) private String critiqueJson;
    private String error;
    private String spanId;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private Long durationMs;
    private Long backoffMs;
    private Long timeoutMs;
    private Integer tokensUsed;
    private java.math.BigDecimal costUsed;
}

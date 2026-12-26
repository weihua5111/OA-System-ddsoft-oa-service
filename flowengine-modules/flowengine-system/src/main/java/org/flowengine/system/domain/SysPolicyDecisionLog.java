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

/** 策略决策审计日志。 */
@Data
@TableName(value = "sys_policy_decision_log", autoResultMap = true)
public class SysPolicyDecisionLog implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "decision_id", type = IdType.AUTO)
    private Long decisionId;
    private String tenantId;
    private String action;
    private String resourceType;
    private String resourceId;
    private Long subjectId;
    private String decision;
    private String reason;
    @TableField(typeHandler = JsonbTypeHandler.class) private String obligations;
    private String policyCode;
    private String policyVersion;
    private String capabilityToken;
    private LocalDateTime tokenExpiresAt;
    private String correlationId;
    private Long latencyUs;
    private LocalDateTime decidedAt;
}
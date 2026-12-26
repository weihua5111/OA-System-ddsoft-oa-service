package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 模型决策留痕（GS-02 WP-2）：仅存结构化决策字段与摘要，不存原始 prompt/输出原文。
 * 每次 /model-gateway/invoke 返回（成功 / stub / 失败降级）落一条，只读回放按 correlation_id 查询。
 */
@Data
@TableName("sys_model_decision")
public class SysModelDecision implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "decision_id", type = IdType.AUTO)
    private Long decisionId;
    private String tenantId;
    private String correlationId;
    private String endpointCode;
    private String provider;
    private String model;
    private String status;
    private String intent;
    private String selectedAction;
    private Boolean requiresHuman;
    private String outputDigest;
    private String decisionDigest;
    private String promptAuditHash;
    private LocalDateTime createdAt;
}

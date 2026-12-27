package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM AI 操作审计日志（im_ai_audit_log）。
 * 20261227-chenweihua：安全底座留痕，记录动作、耗时、是否拦截与摘要信息；不存明文敏感内容。
 */
@Data
@TableName("im_ai_audit_log")
public class ImAiAuditLog implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private Long userId;
    private String action;
    private String sessionId;
    private String sessionType;
    private Boolean blocked;
    private Integer durationMs;
    private String detail;
    private LocalDateTime createdAt;
}

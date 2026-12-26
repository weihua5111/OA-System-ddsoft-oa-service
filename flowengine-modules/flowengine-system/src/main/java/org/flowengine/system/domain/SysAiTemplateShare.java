package org.flowengine.system.domain;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

/** 模板分享令牌记录：支持 VIEW / USE / COPY 权限与过期、撤销。 */
@Data
@TableName("sys_ai_template_share")
public class SysAiTemplateShare implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value = "share_id", type = IdType.AUTO) private Long shareId;
    private String tenantId;
    private Long templateId;
    private String token;
    private String permission;
    private LocalDateTime expiresAt;
    private LocalDateTime revokedAt;
    private Long createdBy;
    private LocalDateTime createdAt;
}

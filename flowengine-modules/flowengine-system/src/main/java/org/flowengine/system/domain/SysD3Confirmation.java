package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 服务端签发的一次性人工确认凭据（HITL 门禁）。 */
@Data
@TableName("sys_d3_confirmation")
public class SysD3Confirmation implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String token;
    private String action;
    private String aggregateType;
    private String aggregateId;
    private String payloadDigest;
    private Long issuedBy;
    private String status;
    private Integer ttlSeconds;
    private LocalDateTime expiresAt;
    private LocalDateTime usedAt;
    private LocalDateTime createdAt;
}

package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 开放接口 API Key（仅存哈希与脱敏前缀）。 */
@Data
@TableName("sys_open_api_key")
public class SysOpenApiKey implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "key_id", type = IdType.AUTO)
    private Long keyId;
    private String tenantId;
    private String keyPrefix;
    private String keyHash;
    private String name;
    private String status;
    private LocalDateTime expiresAt;
    private Long rotatedFrom;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime revokedAt;
}
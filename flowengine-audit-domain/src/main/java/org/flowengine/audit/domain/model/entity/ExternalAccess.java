package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 外部审计/认证账号授权（BE-W01-11）：最小权限 + 有效期 + 只读 + 水印 + 下载限制 + 访问留痕。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ExternalAccess extends AuditEntity {

    private String applicantName;

    private String agencyName;

    private String accountName;

    private String purpose;

    /** 授权资源范围（部门/模块编码列表 JSON） */
    private String resourceScope;

    private String scopeText;

    private Integer readonly;

    private Integer downloadLimit;

    private String watermarkText;

    private LocalDateTime expiresAt;

    private LocalDateTime revokedAt;

    private LocalDateTime lastAccessAt;

    /** ACTIVE / EXPIRED / REVOKED */
    private String status;

    private String remark;
}

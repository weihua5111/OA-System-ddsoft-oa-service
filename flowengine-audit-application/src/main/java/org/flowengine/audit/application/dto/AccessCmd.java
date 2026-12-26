package org.flowengine.audit.application.dto;

import java.time.LocalDateTime;

/**
 * 外审授权新增/修改入参。resourceScope 为授权资源范围（部门/模块编码列表 JSON）。
 */
public record AccessCmd(
        String applicantName,
        String agencyName,
        String accountName,
        String purpose,
        String resourceScope,
        String scopeText,
        Integer readonly,
        Integer downloadLimit,
        String watermarkText,
        LocalDateTime expiresAt,
        String remark) {
}

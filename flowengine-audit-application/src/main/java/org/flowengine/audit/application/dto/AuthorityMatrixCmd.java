package org.flowengine.audit.application.dto;

import java.time.LocalDate;

/** 授权矩阵主档新增/修改入参。 */
public record AuthorityMatrixCmd(
        String code,
        String name,
        Integer versionNo,
        LocalDate effectiveDate,
        String approvalLevel,
        String status,
        String ownerId,
        String ownerName,
        String remark) {
}

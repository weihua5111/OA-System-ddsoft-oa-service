package org.flowengine.audit.application.dto;

import java.time.LocalDate;
import java.util.List;

/** 制度新增/修改入参。 */
public record PolicyCmd(
        String code,
        String name,
        String category,
        Integer versionNo,
        String versionLabel,
        String status,
        LocalDate effectiveDate,
        LocalDate abolishDate,
        LocalDate expireDate,
        String clauses,
        String ownerId,
        String ownerName,
        String remark,
        List<String> processIds) {
}

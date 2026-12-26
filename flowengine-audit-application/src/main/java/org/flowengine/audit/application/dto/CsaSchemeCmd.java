package org.flowengine.audit.application.dto;

import java.time.LocalDate;

/**
 * CSA 方案新增 / 修改入参。
 */
public record CsaSchemeCmd(
        String name,
        Integer assessYear,
        LocalDate periodStart,
        LocalDate periodEnd,
        String scope,
        String method,
        String scopeOrgs,
        String scopeProcesses,
        String workGroup,
        String ownerId,
        String ownerName,
        LocalDate plannedStart,
        LocalDate plannedEnd,
        String remark
) {
}

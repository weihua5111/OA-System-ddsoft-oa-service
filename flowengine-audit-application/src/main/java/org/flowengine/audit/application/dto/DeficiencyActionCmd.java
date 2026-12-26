package org.flowengine.audit.application.dto;

import java.time.LocalDate;

/**
 * 整改措施新增/保存入参。
 */
public record DeficiencyActionCmd(
        String id,
        String deficiencyId,
        String measure,
        String ownerId,
        String ownerName,
        String ownerDept,
        LocalDate deadline,
        Integer progress,
        String evidence,
        Integer sort) {
}

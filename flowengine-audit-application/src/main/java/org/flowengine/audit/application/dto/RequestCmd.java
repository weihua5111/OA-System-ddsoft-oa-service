package org.flowengine.audit.application.dto;

import java.time.LocalDate;

/**
 * PBC 需求新增入参。
 */
public record RequestCmd(
        String title,
        String category,
        String period,
        LocalDate deadline,
        String requester,
        String provider,
        String remark) {
}

package org.flowengine.community.application.oa.dto;

import java.time.LocalDate;

/**
 * 报表DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record ReportDTO(
    String id,
    String projectId,
    String userId,
    String userName,
    LocalDate reportDate,
    String content,
    String workHour,
    String status,
    String createTime
) {
}

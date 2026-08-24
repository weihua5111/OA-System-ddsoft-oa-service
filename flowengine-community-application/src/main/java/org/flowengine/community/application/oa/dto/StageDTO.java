package org.flowengine.community.application.oa.dto;

import java.util.List;

/**
 * 阶段DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record StageDTO(
    String id,
    String projectId,
    String parentStageId,
    String stageName,
    String description,
    String managerId,
    String managerName,
    String workHour,
    String startDate,
    String endDate,
    Integer progress,
    Integer sort,
    List<StageDTO> children
) {
}

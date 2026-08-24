package org.flowengine.community.facade.dto;

import java.time.LocalDate;

/**
 * 里程碑DTO
 *
 * @author 陈伟华
 */
public record MilestoneDTO(
    String id,
    String projectId,
    String milestoneName,
    String description,
    LocalDate planDate,
    LocalDate actualDate,
    String status,
    Integer progress,
    Integer sort
) {
}

package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

/**
 * 里程碑创建DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record MilestoneCreateDTO(
    @NotBlank(message = "里程碑名称不能为空")
    String milestoneName,
    String description,
    @NotBlank(message = "计划完成日期不能为空")
    LocalDate planDate,
    Integer sort
) {
}

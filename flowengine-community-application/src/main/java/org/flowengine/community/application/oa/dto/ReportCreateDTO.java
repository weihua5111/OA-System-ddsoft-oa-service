package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

/**
 * 报表创建DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record ReportCreateDTO(
    @NotBlank(message = "汇报内容不能为空")
    String content,
    @NotBlank(message = "汇报日期不能为空")
    LocalDate reportDate,
    String workHour
) {
}

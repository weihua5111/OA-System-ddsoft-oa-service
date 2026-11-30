package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 汇报评价入参
 *
 * <p>：负责人对参与人汇报的评价必须给出「是否认可」，
 * 认可/不认可都要写理由（reviewComment），结项汇报前所有参与人汇报都需已被评价。
 *
 * @param reviewComment 评价理由
 * @param approved      是否认可 true认可 false不认可
 */
public record OaTaskReportReviewDTO(
        @NotBlank String reviewComment,
        @NotNull Boolean approved
) {
}

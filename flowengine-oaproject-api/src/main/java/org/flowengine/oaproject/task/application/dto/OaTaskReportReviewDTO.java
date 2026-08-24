package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 汇报批阅入参（B-P1-05）
 *
 * @param reviewComment 批阅意见
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskReportReviewDTO(
        @NotBlank String reviewComment
) {
}
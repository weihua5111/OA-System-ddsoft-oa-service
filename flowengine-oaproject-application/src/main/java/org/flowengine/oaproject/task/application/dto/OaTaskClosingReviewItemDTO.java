package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 结项汇报中对单条参与人汇报的评价项
 *
 * <p>20261023-chenweihua：负责人结项前必须逐条评价参与人汇报，
 * 无论认可与否都要写理由；已评价过的可再次评价（覆盖），也可跳过不评价。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskClosingReviewItemDTO(
        @NotNull Long reportId,
        @NotNull Boolean approved,
        @NotBlank String reviewComment
) {
}

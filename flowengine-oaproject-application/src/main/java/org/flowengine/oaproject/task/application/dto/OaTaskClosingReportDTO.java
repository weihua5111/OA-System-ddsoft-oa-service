package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 负责人结项汇报入参（汇报内容 + 逐条评价 + 标记完成 合一步）
 *
 * <p>20261023-chenweihua：整体任务是否完成只能由负责人通过结项汇报标记，
 * reviews 中未评价过的参与人汇报必须补齐评价，服务层会做门槛校验；
 * finished=1 时同步把任务置为已完成并写状态日志。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskClosingReportDTO(
        @NotNull Long taskId,
        @NotBlank String content,
        /** 整体是否完成 0未完成 1已完成 */
        @NotNull @Min(0) @Max(1) Integer finished,
        /** 未完成时回填的完成百分比 0-100 */
        @Min(0) @Max(100) Integer progress,
        @Valid List<OaTaskClosingReviewItemDTO> reviews
) {
}

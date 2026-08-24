package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * 定时提交请求DTO
 *
 * @author 陈伟华 Developer
 * @since JDK 25
 */
@Schema(description = "定时提交请求")
public record TimingSubmitRequest(
        @Schema(description = "用户ID")
        @NotBlank(message = "用户ID不能为空")
        String userId,

        @Schema(description = "步骤ID")
        @NotBlank(message = "步骤ID不能为空")
        String stepId,

        @Schema(description = "定时提交时间")
        @NotNull(message = "定时提交时间不能为空")
        @Future(message = "定时提交时间必须是未来时间")
        LocalDateTime timingSubmitTime,

        @Schema(description = "审批意见")
        String opinion,

        @Schema(description = "审批结果: 1=同意, 2=不同意")
        @NotNull(message = "审批结果不能为空")
        Integer approvalResult,

        @Schema(description = "下一步骤ID")
        String nextStepId,

        @Schema(description = "发起人")
        String sponsor,

        @Schema(description = "参与人，多个用逗号分隔")
        String participants,

        @Schema(description = "备注")
        String remark
) {}

package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 定时提交 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "定时提交")
public class TimingSubmitDTO {
    /** 任务ID */
    @Schema(description = "任务ID")
    private String taskId;

    /** 用户ID */
    @Schema(description = "用户ID")
    private String userId;

    /** 登录名 */
    @Schema(description = "登录名")
    private String loginName;

    /** 审批意见 */
    @Schema(description = "审批意见")
    private String opinion;

    /** 提交结果: pass=通过, reject=驳回 */
    @Schema(description = "提交结果")
    private String result;

    /** 定时提交时间 */
    @Schema(description = "定时提交时间")
    private LocalDateTime submitTime;

    /** 租户ID */
    @Schema(description = "租户ID")
    private String tenantId;
}

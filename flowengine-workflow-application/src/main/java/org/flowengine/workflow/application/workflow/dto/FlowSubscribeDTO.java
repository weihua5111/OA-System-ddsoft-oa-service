package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程订阅DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程订阅请求")
public class FlowSubscribeDTO {
    @Schema(description = "流程实例ID")
    @NotBlank(message = "实例ID不能为空")
    private String instId;

    @Schema(description = "订阅类型: all-全部动作, comment-仅评论, status-状态变更")
    private String subscribeType;

    @Schema(description = "过期时间（可选）")
    private String expireTime;
}

package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 订阅结果DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "订阅结果")
public class SubscribeResult {
    @Schema(description = "订阅ID")
    private String subscribeId;

    @Schema(description = "是否成功")
    private boolean success;

    @Schema(description = "结果消息")
    private String message;
}

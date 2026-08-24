package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 订阅结果VO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "订阅结果")
public class SubscribeResultVO {
    @Schema(description = "是否成功")
    private boolean success;

    @Schema(description = "消息")
    private String message;

    @Schema(description = "订阅类型")
    private String subscribeType;

    @Schema(description = "过期时间")
    private String expireTime;
}

package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 订阅请求DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "订阅请求")
public class SubscribeRequest {
    @Schema(description = "订阅类型: PROCESS_DEF-按流程定义, PROCESS_INST-按流程实例")
    private String subscribeType;

    @Schema(description = "流程定义Key")
    private String procKey;

    @Schema(description = "流程实例ID（可选）")
    private String instId;

    @Schema(description = "通知方式: IN_APP-站内消息, SMS-短信, EMAIL-邮件, ALL-全部")
    private String notifyTypes;
}

package org.flowengine.workflow.application.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 停止流程实例请求DTO (record)
 * 用于接收停止流程实例的请求参数
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StopProcessInstDTO {
    private String instId;
    private String stepId;
    private String reason;
    private String operatorId;

    /**
     * 创建停止请求（不含步骤和原因）
     */
    public static StopProcessInstDTO of(String instId) {
        return new StopProcessInstDTO(instId, null, null, null);
    }

    /**
     * 创建停止请求（含原因）
     */
    public static StopProcessInstDTO of(String instId, String reason) {
        return new StopProcessInstDTO(instId, null, reason, null);
    }
}

package org.flowengine.workflow.application.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 删除流程实例请求DTO
 * 用于接收删除流程实例的请求参数
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeleteProcessInstDTO {
    private String instId;
    private String reason;
    private String operatorId;

    /**
     * 创建删除请求（不含操作人）
     */
    public static DeleteProcessInstDTO of(String instId, String reason) {
        return new DeleteProcessInstDTO(instId, reason, null);
    }
}
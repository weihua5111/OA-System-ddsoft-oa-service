package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 催办请求DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "催办请求")
public class UrgeRequest {
    @Schema(description = "流程实例ID")
    private String instId;

    @Schema(description = "催办备注")
    private String remark;
}

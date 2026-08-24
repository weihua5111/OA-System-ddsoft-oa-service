package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 收藏请求DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "收藏请求")
public class FavoriteRequest {
    @Schema(description = "收藏类型: PROCESS_DEF-收藏流程定义, PROCESS_INST-收藏流程实例")
    private String favoriteType;

    @Schema(description = "流程定义Key")
    private String procKey;

    @Schema(description = "流程实例ID（可选）")
    private String instId;

    @Schema(description = "收藏夹名称")
    private String folderName;
}

package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 催办结果VO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "催办结果")
public class UrgeResultVO {
    @Schema(description = "是否成功")
    private boolean success;

    @Schema(description = "催办数量")
    private int urgeCount;

    @Schema(description = "消息")
    private String message;

    @Schema(description = "被催办人列表")
    private List<UrgeTargetVO> targets;
}

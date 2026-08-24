package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 柱状图统计数据VO
 * 用于展示各流程定义的使用次数
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "柱状图统计数据")
public class HistogramDataVO {
    @Schema(description = "流程定义ID")
    private String procDefId;

    @Schema(description = "流程定义名称")
    private String procDefName;

    @Schema(description = "实例数量")
    private Long count;
}

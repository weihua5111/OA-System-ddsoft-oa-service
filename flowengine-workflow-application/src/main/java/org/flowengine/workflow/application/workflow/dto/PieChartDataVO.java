package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 饼图统计数据VO
 * 用于展示各状态流程实例占比
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "饼图统计数据")
public class PieChartDataVO {
    @Schema(description = "状态值: 1-申请, 2-执行中, 3-已办结")
    private Integer status;

    @Schema(description = "状态名称")
    private String statusName;

    @Schema(description = "实例数量")
    private Long count;

    @Schema(description = "占比百分比")
    private Double percentage;
}

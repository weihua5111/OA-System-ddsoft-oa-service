package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 月度工作统计数据VO
 * 用于展示每月的工作量统计（发起数、办理数、办结数）
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "月度工作统计数据")
public class MonthlyWorkDataVO {
    @Schema(description = "月份 (YYYY-MM)")
    private String month;

    @Schema(description = "发起数量")
    private Long started;

    @Schema(description = "已办理数量")
    private Long handled;

    @Schema(description = "已办结数量")
    private Long completed;
}

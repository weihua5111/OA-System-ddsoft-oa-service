package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程监控VO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程监控统计响应对象")
public class ProcessMonitorVO {
    @Schema(description = "统计日期")
    private String statDate;

    @Schema(description = "流程定义Key")
    private String procDefKey;

    @Schema(description = "流程定义名称")
    private String procDefName;

    @Schema(description = "发起数量")
    private Long startCount;

    @Schema(description = "完成数量")
    private Long completeCount;

    @Schema(description = "进行中数量")
    private Long runningCount;

    @Schema(description = "退回数量")
    private Long rejectCount;

    @Schema(description = "撤销数量")
    private Long cancelCount;

    @Schema(description = "平均处理时长(分钟)")
    private Double avgDuration;
}

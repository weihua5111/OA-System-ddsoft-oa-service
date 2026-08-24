package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 数据中心汇总数据DTO
 * 包含任务统计和流程统计
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "数据中心汇总数据DTO")
public class DataCenterSummaryDTO {

    @Schema(description = "任务总数")
    private Integer totalTasks;

    @Schema(description = "已完成任务数")
    private Integer completedTasks;

    @Schema(description = "进行中任务数")
    private Integer ongoingTasks;

    @Schema(description = "逾期任务数")
    private Integer overdueTasks;

    @Schema(description = "流程总数")
    private Integer totalFlows;

    @Schema(description = "已完成流程数")
    private Integer completedFlows;

    @Schema(description = "待处理流程数")
    private Integer pendingFlows;

    @Schema(description = "效率(%)")
    private Double efficiency;
}

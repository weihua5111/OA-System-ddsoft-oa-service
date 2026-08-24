package org.flowengine.report.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报表执行历史 VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表执行历史")
public class ReportExecutionVO {

    @Schema(description = "执行ID")
    private String executionId;

    @Schema(description = "报表ID")
    private String reportId;

    @Schema(description = "执行状态: RUNNING-运行中, SUCCESS-成功, FAILED-失败")
    private String status;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "执行耗时(ms)")
    private Long duration;

    @Schema(description = "返回行数")
    private Long rowCount;

    @Schema(description = "执行用户")
    private String userId;

    @Schema(description = "错误信息")
    private String errorMessage;

    @Schema(description = "参数值")
    private java.util.Map<String, Object> paramValues;
}
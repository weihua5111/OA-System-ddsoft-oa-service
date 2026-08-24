package org.flowengine.report.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 报表调度请求 DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表调度配置")
public class ScheduleRequestDTO {

    @Schema(description = "是否启用调度")
    private Boolean enabled;

    @Schema(description = "调度类型: ONCE-执行一次, MINUTE-每分钟, HOURLY-每小时, DAILY-每天, WEEKLY-每周, MONTHLY-每月")
    private String scheduleType;

    @Schema(description = "Cron表达式")
    private String cronExpression;

    @Schema(description = "执行时间点 (针对简单调度)")
    private String executeTime;

    @Schema(description = "输出格式: XLSX, PDF, CSV")
    private String outputFormat;

    @Schema(description = "接收邮箱 (多个用逗号分隔)")
    private String emails;

    @Schema(description = "备注")
    private String remark;
}
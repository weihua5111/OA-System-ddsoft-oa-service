package org.flowengine.attendance.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 全员考勤汇总里的「某人某一天」明细 DTO
 *
 * <p>20261031-chenweihua：对应 CRM「考勤统计」页的「人 × 当月每一天」色点宽表。</p>
 *
 * <p>取值口径：没有的事实一律给 null，不给「看起来正常」的默认值 ——
 * 没有上班打卡就是 checkInTime=null，取不到缺卡结论就是 absent=null。</p>
 *
 * @author 陈伟华
 * @since 2026-10-31
 */
@Data
@Schema(description = "某人某一天的考勤明细")
public class AttendanceDaySummaryDTO {

    @Schema(description = "日期 yyyy-MM-dd")
    private String checkDate;

    @Schema(description = "当天整体状态：正常/迟到/早退/异常")
    private String status;

    @Schema(description = "上班打卡时间 HH:mm:ss（无上班打卡为 null）")
    private String checkInTime;

    @Schema(description = "下班打卡时间 HH:mm:ss（无下班打卡为 null）")
    private String checkOutTime;

    @Schema(description = "当天迟到分钟（当天没有迟到记录则为 null）")
    private Integer lateMinutes;

    @Schema(description = "当天早退分钟（当天没有早退记录则为 null）")
    private Integer earlyLeaveMinutes;

    @Schema(description = "当天是否缺卡；取不到缺卡结论时为 null（没有缺卡事实不等于「没缺卡」）")
    private Boolean absent;
}

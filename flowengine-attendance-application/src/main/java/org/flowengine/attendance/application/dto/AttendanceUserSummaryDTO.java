package org.flowengine.attendance.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 全员考勤汇总（管理端）响应 DTO
 *
 * <p>20261031-chenweihua：CRM「考勤统计」页的契约 —— 一次拿到「每人每天的状态 + 每人的汇总」。</p>
 *
 * <p>口径提醒：attendance_checkin_record 一天有上下班两条记录，
 * 所以这里的「天数」一律按天去重（两条都正常只算 1 个正常天），
 * 而「分钟」是累加口径（一天多条迟到记录要一起算进分钟）。</p>
 *
 * @author 陈伟华
 * @since 2026-10-31
 */
@Data
@Schema(description = "全员考勤汇总（按人）")
public class AttendanceUserSummaryDTO {

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "用户姓名")
    private String userName;

    @Schema(description = "部门ID")
    private String deptId;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "正常天数（按天去重）")
    private Integer normalDays;

    @Schema(description = "迟到天数（按天去重）")
    private Integer lateDays;

    @Schema(description = "早退天数（按天去重）")
    private Integer earlyLeaveDays;

    @Schema(description = "缺卡天数")
    private Integer absentDays;

    @Schema(description = "累计迟到分钟")
    private Integer totalLateMinutes;

    @Schema(description = "累计早退分钟")
    private Integer totalEarlyLeaveMinutes;

    @Schema(description = "每天一条（只含有考勤记录的日期，没有打卡的那天不出现）")
    private List<AttendanceDaySummaryDTO> days;
}

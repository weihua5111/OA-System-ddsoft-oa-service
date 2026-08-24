package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 打卡统计DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "打卡统计DTO")
public class CheckinStatsDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "应打卡天数")
    private Integer shouldCheckinDays;

    @Schema(description = "已打卡天数")
    private Integer checkedDays;

    @Schema(description = "正常天数")
    private Integer normalDays;

    @Schema(description = "迟到次数")
    private Integer lateCount;

    @Schema(description = "早退次数")
    private Integer earlyLeaveCount;

    @Schema(description = "缺卡次数")
    private Integer absentCount;

    @Schema(description = "请假天数")
    private Integer leaveDays;

    @Schema(description = "外出天数")
    private Integer outingDays;

    @Schema(description = "正常打卡率(%)")
    private Double normalRate;

    @Schema(description = "本月每日打卡情况")
    private List<DailyCheckinDTO> dailyRecords;

    @Data
    @Schema(description = "每日打卡记录")
    public static class DailyCheckinDTO implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @Schema(description = "日期")
        private String date;

        @Schema(description = "上班打卡时间")
        private String startTime;

        @Schema(description = "下班打卡时间")
        private String endTime;

        @Schema(description = "上班状态: 0-未打卡, 1-正常, 2-迟到, 3-缺卡")
        private Integer startStatus;

        @Schema(description = "下班状态: 0-未打卡, 1-正常, 2-早退, 3-缺卡")
        private Integer endStatus;
    }
}

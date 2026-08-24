package org.flowengine.admin.web.personnel.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 人事统计 VO（首页仪表盘用）
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "人事统计")
public class PersonnelStatsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "试用期人数")
    private Integer trialCount = 0;

    @Schema(description = "总人数")
    private Integer totalCount = 0;

    @Schema(description = "新招人员")
    private Integer newHireCount = 0;

    @Schema(description = "离职人员")
    private Integer leaveCount = 0;

    @Schema(description = "本月人力成本(万)")
    private java.math.BigDecimal hrCostMonth = java.math.BigDecimal.ZERO;

    @Schema(description = "总人力成本(万)")
    private java.math.BigDecimal hrCostTotal = java.math.BigDecimal.ZERO;

    @Schema(description = "在岗人数")
    private Integer onJobCount = 0;

    @Schema(description = "待招人数")
    private Integer recruitingCount = 0;

    @Schema(description = "本月入职人数")
    private Integer thisMonthEntryCount = 0;

    @Schema(description = "本月离职人数")
    private Integer thisMonthLeaveCount = 0;

    @Schema(description = "合同到期人数(30天内)")
    private Integer contractExpiringCount = 0;

    @Schema(description = "试用期到期人数(7天内)")
    private Integer probationExpiringCount = 0;
}

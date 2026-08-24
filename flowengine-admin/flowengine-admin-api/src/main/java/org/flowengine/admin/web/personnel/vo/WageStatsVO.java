package org.flowengine.admin.web.personnel.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 工资单统计 VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "工资单统计")
public class WageStatsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "工资单总数")
    private Integer totalCount = 0;

    @Schema(description = "已发布数量")
    private Integer publishedCount = 0;

    @Schema(description = "草稿数量")
    private Integer draftCount = 0;

    @Schema(description = "总金额")
    private java.math.BigDecimal totalAmount = java.math.BigDecimal.ZERO;

    @Schema(description = "总人数")
    private Integer totalEmployeeCount = 0;

    @Schema(description = "本月发放人数")
    private Integer thisMonthEmployeeCount = 0;

    @Schema(description = "本月总金额")
    private java.math.BigDecimal thisMonthAmount = java.math.BigDecimal.ZERO;

    @Schema(description = "平均工资")
    private java.math.BigDecimal averageSalary = java.math.BigDecimal.ZERO;

    @Schema(description = "最高工资")
    private java.math.BigDecimal maxSalary = java.math.BigDecimal.ZERO;

    @Schema(description = "最低工资")
    private java.math.BigDecimal minSalary = java.math.BigDecimal.ZERO;
}

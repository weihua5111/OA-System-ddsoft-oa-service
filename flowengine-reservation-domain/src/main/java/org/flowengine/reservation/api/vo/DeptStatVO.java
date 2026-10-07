package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 部门统计行出参。
 * 20261007-chenweihua：字段与前端 {@code Api.Reservation.DeptStat} 逐项对应。
 *
 * <p>deptId 用 String：部门主键在部分租户下是雪花 ID，返回数字会被 JS 截断，
 * 表现为「导出里的部门 ID 与页面上的不是同一个」。
 *
 * <p>avgScore 保留 null 而不是 0：0 分会与「确实打了 0 分」混淆，
 * 而部门绩效页上「没有评价」和「评价很差」是完全相反的两件事。
 */
@Data
@Schema(description = "部门统计行")
public class DeptStatVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "部门主键")
    private String deptId;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "有效预约量（不含取消/驳回/过期）")
    private Long total;

    @Schema(description = "已完成数")
    private Long completed;

    @Schema(description = "已取消数（含驳回与过期）")
    private Long cancelled;

    @Schema(description = "爽约数")
    private Long noshow;

    @Schema(description = "平均评分，无评价时为 null")
    private Double avgScore;

    @Schema(description = "完成率（0-1），总量为 0 时为 null")
    private Double completeRate;
}

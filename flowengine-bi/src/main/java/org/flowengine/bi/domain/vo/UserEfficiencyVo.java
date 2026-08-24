package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 个人效率分析VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class UserEfficiencyVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 总任务数 */
    private Long totalTaskCount;

    /** 已完成任务数 */
    private Long completedTaskCount;

    /** 超期任务数 */
    private Long overdueTaskCount;

    /** 平均完成时长(小时) */
    private BigDecimal avgCompleteTime;

    /** 完成率(%) */
    private BigDecimal completionRate;

    /** 准时率(%) */
    private BigDecimal onTimeRate;

    /** 效率评分 */
    private BigDecimal efficiencyScore;
}

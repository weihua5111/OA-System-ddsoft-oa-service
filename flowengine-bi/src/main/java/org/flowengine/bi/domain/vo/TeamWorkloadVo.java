package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 团队工作量分析VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class TeamWorkloadVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 成员数量 */
    private Integer memberCount;

    /** 总任务数 */
    private Long totalTaskCount;

    /** 进行中任务数 */
    private Long inProgressCount;

    /** 已完成任务数 */
    private Long completedCount;

    /** 超期任务数 */
    private Long overdueCount;

    /** 平均工作负荷(%) */
    private BigDecimal avgWorkload;

    /** 负载等级: low/normal/high/critical */
    private String workloadLevel;
}

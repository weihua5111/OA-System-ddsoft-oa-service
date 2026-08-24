package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 任务统计VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class BiTaskStatVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 总数 */
    private Long totalCount;

    /** 待办数 */
    private Long todoCount;

    /** 进行中数 */
    private Long inProgressCount;

    /** 已完成数 */
    private Long completedCount;

    /** 超期数 */
    private Long overdueCount;

    /** 完成率(%) */
    private BigDecimal completionRate;

    /** 平均完成时长(小时) */
    private BigDecimal avgDuration;

    /** 按状态分组统计 */
    private Map<String, Long> byStatus;

    /** 按优先级分组统计 */
    private Map<String, Long> byPriority;

    /** 按部门分组统计 */
    private List<DeptStatVo> byDept;

    /** 趋势数据 */
    private List<TrendVo> trend;
}

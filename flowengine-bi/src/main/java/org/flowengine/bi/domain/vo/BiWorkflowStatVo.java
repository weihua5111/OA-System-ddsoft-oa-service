package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 流程统计VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class BiWorkflowStatVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 总数 */
    private Long totalCount;

    /** 运行中数 */
    private Long runningCount;

    /** 已完成数 */
    private Long completedCount;

    /** 已取消数 */
    private Long cancelledCount;

    /** 平均处理时长(小时) */
    private BigDecimal avgProcessTime;

    /** 按流程类型分组统计 */
    private Map<String, Long> byType;

    /** 按部门分组统计 */
    private List<DeptStatVo> byDept;

    /** 趋势数据 */
    private List<TrendVo> trend;

    /** 效率分析 */
    private EfficiencyVo efficiency;
}

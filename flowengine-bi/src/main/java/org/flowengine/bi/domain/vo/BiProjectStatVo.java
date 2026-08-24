package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 项目统计VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class BiProjectStatVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 总数 */
    private Long totalCount;

    /** 正常数 */
    private Long normalCount;

    /** 延期数 */
    private Long delayedCount;

    /** 已完成数 */
    private Long completedCount;

    /** 完成率(%) */
    private BigDecimal completionRate;

    /** 准时率(%) */
    private BigDecimal onTimeRate;

    /** 平均进度(%) */
    private BigDecimal avgProgress;

    /** 按状态分组统计 */
    private Map<String, Long> byStatus;

    /** 按部门分组统计 */
    private List<DeptStatVo> byDept;

    /** 趋势数据 */
    private List<TrendVo> trend;

    /** 项目排名 */
    private List<ProjectRankingVo> ranking;
}

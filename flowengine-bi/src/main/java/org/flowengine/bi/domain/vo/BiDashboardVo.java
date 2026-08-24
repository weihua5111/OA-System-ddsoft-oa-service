package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * BI仪表盘概览VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class BiDashboardVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目统计数据 */
    private BiProjectStatVo projectStat;

    /** 任务统计数据 */
    private BiTaskStatVo taskStat;

    /** 流程统计数据 */
    private BiWorkflowStatVo workflowStat;

    /** 趋势数据 */
    private Map<String, List<TrendVo>> trends;

    /** 排名数据 */
    private RankingVo ranking;
}

package org.flowengine.bi.service;

import org.flowengine.bi.domain.vo.BiWorkflowStatVo;
import org.flowengine.bi.domain.vo.EfficiencyVo;
import org.flowengine.bi.domain.vo.TrendVo;
import org.flowengine.bi.domain.vo.WorkflowRankingVo;

import java.util.List;
import java.util.Map;

/**
 * BI流程统计服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface BiWorkflowService {

    /**
     * 获取流程总览
     *
     * @return 流程统计VO
     */
    BiWorkflowStatVo getOverview();

    /**
     * 按流程类型统计
     *
     * @return 类型统计数据
     */
    Map<String, Long> getStatByType();

    /**
     * 按部门统计
     *
     * @return 部门统计数据
     */
    Object getStatByDept();

    /**
     * 效率分析
     *
     * @return 效率分析数据
     */
    EfficiencyVo getEfficiency();

    /**
     * 平均处理时间
     *
     * @param processDefinitionId 流程定义ID
     * @return 平均处理时间
     */
    Object getAvgProcessTime(String processDefinitionId);

    /**
     * 趋势分析
     *
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @return 趋势数据
     */
    List<TrendVo> getTrend(String startDate, String endDate);

    /**
     * 流程排名
     *
     * @param limit 返回数量
     * @return 流程排名列表
     */
    List<WorkflowRankingVo> getRanking(Integer limit);
}

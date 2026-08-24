package org.flowengine.bi.service;

import org.flowengine.bi.domain.vo.BiDashboardVo;

/**
 * BI仪表盘服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface BiDashboardService {

    /**
     * 获取全局概览数据
     *
     * @return 仪表盘数据
     */
    BiDashboardVo getOverview();

    /**
     * 获取精简版概览(移动端)
     *
     * @return 精简仪表盘数据
     */
    BiDashboardVo getCompactOverview();

    /**
     * 获取项目统计概览
     *
     * @return 项目统计数据
     */
    BiDashboardVo getProjectOverview();

    /**
     * 获取任务统计概览
     *
     * @return 任务统计数据
     */
    BiDashboardVo getTaskOverview();

    /**
     * 获取流程统计概览
     *
     * @return 流程统计数据
     */
    BiDashboardVo getWorkflowOverview();

    /**
     * 获取趋势数据
     *
     * @param type     趋势类型: project/task/workflow
     * @param timeRange 时间范围: day/week/month/year
     * @return 趋势数据列表
     */
    Object getTrend(String type, String timeRange);

    /**
     * 获取排名数据
     *
     * @param type 排名类型: project/task/workflow
     * @param limit 返回数量
     * @return 排名数据
     */
    Object getRanking(String type, Integer limit);
}

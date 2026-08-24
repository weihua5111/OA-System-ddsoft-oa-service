package org.flowengine.bi.application.service;

import org.flowengine.bi.domain.vo.*;

import java.util.List;
import java.util.Map;

/**
 * BI聚合服务接口
 * <p>
 * 通过Application Service接口访问业务模块数据，构建BI专属视图
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface BiAggregationService {

    // ========== 项目聚合 ==========

    /**
     * 获取项目汇总信息
     *
     * @param projectId 项目ID
     * @return 项目汇总视图
     */
    BiProjectSummaryVO getProjectSummary(Long projectId);

    /**
     * 获取项目列表(带分页)
     *
     * @param params 查询参数(projectName, status, leaderId, pageNo, pageSize)
     * @return 分页结果
     */
    Map<String, Object> getProjectList(Map<String, Object> params);

    /**
     * 获取项目趋势统计
     *
     * @param timeType 时间类型: day/week/month/year
     * @return 趋势数据列表
     */
    List<TrendVo> getProjectTrend(String timeType);

    /**
     * 获取项目排名
     *
     * @param limit 返回数量
     * @return 项目排名列表
     */
    List<ProjectRankingVo> getProjectRanking(Integer limit);

    /**
     * 按状态获取项目统计
     *
     * @return 状态-数量映射
     */
    Map<String, Long> getProjectStatByStatus();

    // ========== 任务聚合 ==========

    /**
     * 获取任务汇总信息
     *
     * @param taskId 任务ID
     * @return 任务汇总视图
     */
    BiTaskSummaryVO getTaskSummary(Long taskId);

    /**
     * 获取任务列表(带分页)
     *
     * @param params 查询参数(title, status, executorId, pageNo, pageSize)
     * @return 分页结果
     */
    Map<String, Object> getTaskList(Map<String, Object> params);

    /**
     * 获取任务趋势统计
     *
     * @param timeType 时间类型: day/week/month/year
     * @return 趋势数据列表
     */
    List<TrendVo> getTaskTrend(String timeType);

    /**
     * 获取个人效率分析
     *
     * @param limit 返回数量
     * @return 个人效率列表
     */
    List<UserEfficiencyVo> getUserEfficiency(Integer limit);

    /**
     * 获取团队工作量分析
     *
     * @return 团队工作量列表
     */
    List<TeamWorkloadVo> getTeamWorkload();

    // ========== 工作流聚合 ==========

    /**
     * 获取工作流任务汇总信息
     *
     * @param taskId 工作流任务ID
     * @return 工作流任务视图
     */
    BiWorkflowTaskVO getWorkflowTaskSummary(String taskId);

    /**
     * 获取工作流实例汇总信息
     *
     * @param instanceId 流程实例ID
     * @return 工作流实例视图
     */
    BiWorkflowInstanceVO getWorkflowInstanceSummary(String instanceId);

    /**
     * 获取工作流趋势统计
     *
     * @param timeType 时间类型: day/week/month/year
     * @return 趋势数据列表
     */
    List<TrendVo> getWorkflowTrend(String timeType);

    /**
     * 获取工作流排名
     *
     * @param limit 返回数量
     * @return 工作流排名列表
     */
    List<WorkflowRankingVo> getWorkflowRanking(Integer limit);

    // ========== 部门聚合 ==========

    /**
     * 获取部门统计
     *
     * @param type 统计类型: project/task/workflow
     * @return 部门统计数据列表
     */
    List<BiDeptStatVO> getDeptStat(String type);

    // ========== 仪表盘聚合 ==========

    /**
     * 获取BI仪表盘全局概览
     *
     * @return 仪表盘视图
     */
    BiDashboardVo getDashboard();

    /**
     * 获取精简版仪表盘(移动端)
     *
     * @return 精简仪表盘视图
     */
    BiDashboardVo getCompactDashboard();
}

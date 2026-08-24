package org.flowengine.bi.service;

import org.flowengine.bi.domain.vo.*;

import java.util.List;
import java.util.Map;

/**
 * BI任务统计服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface BiTaskService {

    /**
     * 获取任务总览
     *
     * @return 任务统计VO
     */
    BiTaskStatVo getOverview();

    /**
     * 按状态统计
     *
     * @return 状态统计数据
     */
    Map<String, Long> getStatByStatus();

    /**
     * 按优先级统计
     *
     * @return 优先级统计数据
     */
    Map<String, Long> getStatByPriority();

    /**
     * 按负责人统计
     *
     * @return 负责人统计数据
     */
    Object getStatByUser();

    /**
     * 按部门统计
     *
     * @return 部门统计数据
     */
    Object getStatByDept();

    /**
     * 按时间统计
     *
     * @param timeType 时间类型: day/week/month/year
     * @return 时间统计数据
     */
    List<TrendVo> getStatByTime(String timeType);

    /**
     * 超期任务统计
     *
     * @return 超期任务统计数据
     */
    Object getOverdueStat();

    /**
     * 个人效率分析
     *
     * @param limit 返回数量
     * @return 个人效率列表
     */
    List<UserEfficiencyVo> getUserEfficiency(Integer limit);

    /**
     * 团队工作量分析
     *
     * @return 团队工作量列表
     */
    List<TeamWorkloadVo> getTeamWorkload();
}

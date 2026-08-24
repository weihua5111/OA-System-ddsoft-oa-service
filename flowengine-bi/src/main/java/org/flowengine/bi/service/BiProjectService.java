package org.flowengine.bi.service;

import org.flowengine.bi.domain.vo.BiProjectStatVo;
import org.flowengine.bi.domain.vo.ProjectRankingVo;
import org.flowengine.bi.domain.vo.TrendVo;

import java.util.List;
import java.util.Map;

/**
 * BI项目统计服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface BiProjectService {

    /**
     * 获取项目总览
     *
     * @return 项目统计VO
     */
    BiProjectStatVo getOverview();

    /**
     * 按状态统计
     *
     * @return 状态统计数据
     */
    Map<String, Long> getStatByStatus();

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
     * 趋势分析
     *
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @return 趋势数据
     */
    List<TrendVo> getTrend(String startDate, String endDate);

    /**
     * 项目排名
     *
     * @param limit 返回数量
     * @return 项目排名列表
     */
    List<ProjectRankingVo> getRanking(Integer limit);

    /**
     * 项目明细列表
     *
     * @param params 查询参数
     * @return 项目列表
     */
    Object getDetailList(Map<String, Object> params);
}

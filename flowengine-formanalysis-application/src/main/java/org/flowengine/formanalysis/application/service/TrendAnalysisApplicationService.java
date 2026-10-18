package org.flowengine.formanalysis.application.service;

import org.flowengine.formanalysis.application.dto.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 趋势分析应用服务接口
 * 
 * 20260417-陈伟华-表单分析模块：趋势分析应用服务接口
 */
public interface TrendAnalysisApplicationService {

    /**
     * 创建趋势分析
     */
    TrendAnalysisVO createTrend(TrendAnalysisRequestDTO request, String userId);

    /**
     * 更新趋势分析
     */
    TrendAnalysisVO updateTrend(TrendAnalysisRequestDTO request, String userId);

    /**
     * 删除趋势分析（R2-F-20：owner/管理员校验）
     */
    void deleteTrend(Long id, String userId);

    /**
     * 根据ID获取趋势分析
     */
    TrendAnalysisVO getTrendById(Long id);

    /**
     * 查询趋势分析列表
     */
    List<TrendAnalysisVO> listTrends(TrendAnalysisRequestDTO request, String userId);

    /**
     * 统计趋势分析数量
     */
    long countTrends(TrendAnalysisRequestDTO request, String userId);

    /**
     * 获取趋势数据 (图表)
     */
    Map<String, Object> getTrendChartData(Integer formId, String timeDimension,
                                           LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 获取多指标趋势对比
     */
    Map<String, Object> getMultiIndicatorComparison(List<Integer> indicatorIds,
                                                     String timeDimension,
                                                     LocalDateTime startTime,
                                                     LocalDateTime endTime);

    /**
     * 获取趋势预警数据
     */
    List<TrendAnalysisVO> getAnomalyTrends(Integer formId, Double threshold);

    /**
     * 趋势对比分析
     */
    Map<String, Object> compareTrends(Integer formId,
                                       LocalDateTime currentStart,
                                       LocalDateTime currentEnd,
                                       LocalDateTime compareStart,
                                       LocalDateTime compareEnd);

    /**
     * 生成趋势报告
     */
    Map<String, Object> generateTrendReport(Integer formId, String timeDimension,
                                             LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 关注/取消关注趋势分析
     */
    boolean toggleTrendFollow(Long id, String userId);
}
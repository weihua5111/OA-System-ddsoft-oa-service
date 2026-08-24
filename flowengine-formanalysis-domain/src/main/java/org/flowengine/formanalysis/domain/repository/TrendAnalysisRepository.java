package org.flowengine.formanalysis.domain.repository;

import org.flowengine.formanalysis.domain.model.aggregate.TrendAnalysis;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 趋势分析仓储接口
 */
public interface TrendAnalysisRepository {

    /**
     * 保存趋势分析
     */
    TrendAnalysis save(TrendAnalysis trendAnalysis);

    /**
     * 更新趋势分析
     */
    TrendAnalysis update(TrendAnalysis trendAnalysis);

    /**
     * 根据ID查询
     */
    Optional<TrendAnalysis> findById(Long id);

    /**
     * 根据表单ID查询趋势分析列表
     */
    List<TrendAnalysis> findByFormId(Integer formId);

    /**
     * 根据指标ID查询趋势分析列表
     */
    List<TrendAnalysis> findByIndicatorId(Integer indicatorId);

    /**
     * 根据时间维度查询
     */
    List<TrendAnalysis> findByTimeDimension(String timeDimension);

    /**
     * 根据时间范围查询
     */
    List<TrendAnalysis> findByTimeRange(Integer formId, LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 删除趋势分析
     */
    void deleteById(Long id);

    /**
     * 删除表单关联的趋势分析
     */
    void deleteByFormId(Integer formId);

    /**
     * 批量保存趋势分析
     */
    List<TrendAnalysis> batchSave(List<TrendAnalysis> trendAnalyses);

    /**
     * 查询趋势预警数据
     */
    List<TrendAnalysis> findAnomalies(Integer formId, Double threshold);

    /**
     * 统计趋势分析数量
     */
    long countByFormId(Integer formId);
}
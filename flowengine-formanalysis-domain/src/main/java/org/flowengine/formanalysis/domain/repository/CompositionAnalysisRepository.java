package org.flowengine.formanalysis.domain.repository;

import org.flowengine.formanalysis.domain.model.aggregate.CompositionAnalysis;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 组成分析仓储接口
 */
public interface CompositionAnalysisRepository {

    /**
     * 保存组成分析
     */
    CompositionAnalysis save(CompositionAnalysis compositionAnalysis);

    /**
     * 更新组成分析
     */
    CompositionAnalysis update(CompositionAnalysis compositionAnalysis);

    /**
     * 根据ID查询
     */
    Optional<CompositionAnalysis> findById(Long id);

    /**
     * 根据表单ID查询组成分析列表
     */
    List<CompositionAnalysis> findByFormId(Integer formId);

    /**
     * 根据报表ID查询
     */
    List<CompositionAnalysis> findByReportId(Integer reportId);

    /**
     * 根据时间范围查询
     */
    List<CompositionAnalysis> findByTimeRange(Integer formId, LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 删除组成分析
     */
    void deleteById(Long id);

    /**
     * 删除表单关联的组成分析
     */
    void deleteByFormId(Integer formId);

    /**
     * 批量保存组成分析
     */
    List<CompositionAnalysis> batchSave(List<CompositionAnalysis> compositionAnalyses);

    /**
     * 查询占比异常的数据
     */
    List<CompositionAnalysis> findAbnormalPercentage(Integer formId, Double minPercentage);

    /**
     * 统计组成分析数量
     */
    long countByFormId(Integer formId);
}
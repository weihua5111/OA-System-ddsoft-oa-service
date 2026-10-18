package org.flowengine.formanalysis.application.service;

import org.flowengine.formanalysis.application.dto.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 组成分析应用服务接口
 * 
 * 20260417-陈伟华-表单分析模块：组成分析应用服务接口
 */
public interface CompositionAnalysisApplicationService {

    /**
     * 创建组成分析
     */
    CompositionAnalysisVO createComposition(CompositionAnalysisRequestDTO request, String userId);

    /**
     * 更新组成分析
     */
    CompositionAnalysisVO updateComposition(CompositionAnalysisRequestDTO request, String userId);

    /**
     * 删除组成分析（R2-F-20：owner/管理员校验）
     */
    void deleteComposition(Long id, String userId);

    /**
     * 根据ID获取组成分析
     */
    CompositionAnalysisVO getCompositionById(Long id);

    /**
     * 查询组成分析列表
     */
    List<CompositionAnalysisVO> listCompositions(CompositionAnalysisRequestDTO request, String userId);

    /**
     * 统计组成分析数量
     */
    long countCompositions(CompositionAnalysisRequestDTO request, String userId);

    /**
     * 获取饼图数据
     */
    List<Map<String, Object>> getPieChartData(Long compositionId);

    /**
     * 获取柱状图数据
     */
    Map<String, Object> getBarChartData(Long compositionId);

    /**
     * 获取占比分布数据
     */
    Map<String, Double> getDistribution(Long compositionId);

    /**
     * 分析维度分布
     */
    Map<String, Object> analyzeDimensionDistribution(Integer formId, String dimension,
                                                     LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 获取组成分析汇总
     */
    Map<String, Object> getCompositionSummary(Integer formId);

    /**
     * 合并小分组
     */
    CompositionAnalysisVO mergeSmallGroups(Long compositionId, double minPercentage, String userId);
}
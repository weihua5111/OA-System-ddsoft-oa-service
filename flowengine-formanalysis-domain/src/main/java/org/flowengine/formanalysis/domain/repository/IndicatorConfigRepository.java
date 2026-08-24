package org.flowengine.formanalysis.domain.repository;

import org.flowengine.formanalysis.domain.model.aggregate.IndicatorConfig;

import java.util.List;
import java.util.Optional;

/**
 * 指标配置仓储接口
 */
public interface IndicatorConfigRepository {

    /**
     * 保存指标配置
     */
    IndicatorConfig save(IndicatorConfig indicatorConfig);

    /**
     * 更新指标配置
     */
    IndicatorConfig update(IndicatorConfig indicatorConfig);

    /**
     * 根据ID查询
     */
    Optional<IndicatorConfig> findById(Long id);

    /**
     * 根据表单ID查询指标配置列表
     */
    List<IndicatorConfig> findByFormId(Integer formId);

    /**
     * 根据分类ID查询
     */
    List<IndicatorConfig> findByCategoryId(String categoryId);

    /**
     * 根据预警状态查询
     */
    List<IndicatorConfig> findByWarningStatus(String warningStatus);

    /**
     * 查询关注列表
     */
    List<IndicatorConfig> findFollowedByUser(String userId);

    /**
     * 查询可访问的指标
     */
    List<IndicatorConfig> findAccessibleByUser(String userId, List<Long> deptIds);

    /**
     * 根据指标编码查询
     */
    Optional<IndicatorConfig> findByIndicatorCode(String indicatorCode);

    /**
     * 删除指标配置
     */
    void deleteById(Long id);

    /**
     * 删除表单关联的指标配置
     */
    void deleteByFormId(Integer formId);

    /**
     * 批量保存指标配置
     */
    List<IndicatorConfig> batchSave(List<IndicatorConfig> indicatorConfigs);

    /**
     * 统计指标配置数量
     */
    long countByFormId(Integer formId);

    /**
     * 统计预警数量
     */
    long countByWarningStatus(String warningStatus);

    /**
     * 统计关注数量
     */
    long countFollowedByUser(String userId);
}
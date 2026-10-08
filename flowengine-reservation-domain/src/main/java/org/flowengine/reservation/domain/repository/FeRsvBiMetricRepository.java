package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvBiMetric;

import java.util.List;

/**
 * BI 指标配置仓储。P5。
 */
public interface FeRsvBiMetricRepository {

    /** 按面板列指标（按 sort 升序，只取启用） */
    List<FeRsvBiMetric> listByPanel(Long panelId);

    /** 新增（params jsonb 手写 SQL） */
    int insert(FeRsvBiMetric metric);

    /** 更新（params jsonb 手写 SQL） */
    int update(FeRsvBiMetric metric);

    /** 逻辑删除 */
    int deleteById(Long id);
}

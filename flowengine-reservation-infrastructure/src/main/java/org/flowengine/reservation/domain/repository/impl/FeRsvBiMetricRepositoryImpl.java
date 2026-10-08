package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvBiMetric;
import org.flowengine.reservation.domain.repository.FeRsvBiMetricRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvBiMetricMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * BI 指标配置仓储实现。params jsonb 走手写 SQL。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvBiMetricRepositoryImpl implements FeRsvBiMetricRepository {

    private final FeRsvBiMetricMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public List<FeRsvBiMetric> listByPanel(Long panelId) {
        return mapper.selectList(new LambdaQueryWrapper<FeRsvBiMetric>()
                .eq(FeRsvBiMetric::getPanelId, panelId)
                .eq(FeRsvBiMetric::getDelFlag, NOT_DELETED)
                .eq(FeRsvBiMetric::getStatus, "0")
                .orderByAsc(FeRsvBiMetric::getSort));
    }

    @Override
    public int insert(FeRsvBiMetric metric) {
        return mapper.insertWithJsonb(metric);
    }

    @Override
    public int update(FeRsvBiMetric metric) {
        return mapper.updateWithJsonb(metric);
    }

    @Override
    public int deleteById(Long id) {
        FeRsvBiMetric row = new FeRsvBiMetric().setId(id).setDelFlag("1");
        return mapper.updateById(row);
    }
}

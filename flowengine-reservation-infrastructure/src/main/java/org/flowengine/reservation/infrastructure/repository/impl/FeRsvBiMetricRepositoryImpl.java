package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvBiMetric;
import org.flowengine.reservation.domain.repository.FeRsvBiMetricRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvBiMetricMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvBiMetricConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvBiMetricPO;

/**
 * BI 指标配置仓储实现。
 * 20261009-chenweihua：params 是 jsonb 列，原先靠 XML 手写 {@code ::jsonb} cast。
 * 现改由 PO 上的 {@code @TableField(typeHandler = JsonbTypeHandler.class)} 承担，
 * 写路径回到 MP 自动 insert/updateById，与 FeRsvServiceRepositoryImpl 一致（规范 §5.7 零 XML）。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvBiMetricRepositoryImpl implements FeRsvBiMetricRepository {

    private final FeRsvBiMetricMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public List<FeRsvBiMetric> listByPanel(Long panelId) {
        return mapper.selectList(new LambdaQueryWrapper<FeRsvBiMetricPO>()
                .eq(FeRsvBiMetricPO::getPanelId, panelId)
                .eq(FeRsvBiMetricPO::getDelFlag, NOT_DELETED)
                .eq(FeRsvBiMetricPO::getStatus, "0")
                .orderByAsc(FeRsvBiMetricPO::getSort)).stream().map(FeRsvBiMetricConverter::toDomain).toList();
    }

    @Override
    public int insert(FeRsvBiMetric metric) {
        return mapper.insert(FeRsvBiMetricConverter.toPO(metric));
    }

    @Override
    public int update(FeRsvBiMetric metric) {
        return mapper.updateById(FeRsvBiMetricConverter.toPO(metric));
    }

    @Override
    public int deleteById(Long id) {
        FeRsvBiMetric row = new FeRsvBiMetric().setId(id).setDelFlag("1");
        return mapper.updateById(FeRsvBiMetricConverter.toPO(row));
    }
}

package org.flowengine.indicator.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.indicator.domain.model.IndUnitAgg;
import org.flowengine.indicator.domain.repository.IndUnitValueRepository;
import org.flowengine.indicator.infrastructure.mapper.IndUnitValueMapper;
import org.flowengine.indicator.infrastructure.persistence.IndUnitValuePO;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

/**
 * 20261115-chenweihua
 * 单位口径聚合仓储实现。
 */
@RequiredArgsConstructor
@Repository
public class IndUnitValueRepositoryImpl implements IndUnitValueRepository {

    private final IndUnitValueMapper mapper;

    @Override
    public List<IndUnitAgg> findByIndicatorId(String indicatorId) {
        LambdaQueryWrapper<IndUnitValuePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(IndUnitValuePO::getIndicatorId, indicatorId)
            .orderByAsc(IndUnitValuePO::getOrgId);
        return mapper.selectList(wrapper).stream().map(po -> {
            IndUnitAgg agg = new IndUnitAgg();
            agg.setOrgId(po.getOrgId());
            agg.setCur(doubleOf(po.getCurValue()));
            agg.setCum(doubleOf(po.getCumValue()));
            agg.setCumLast(doubleOf(po.getCumLast()));
            agg.setPlanCum(doubleOf(po.getPlanCum()));
            return agg;
        }).toList();
    }

    private static double doubleOf(BigDecimal value) {
        return value != null ? value.doubleValue() : 0;
    }
}
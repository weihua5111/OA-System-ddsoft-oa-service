package org.flowengine.indicator.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.indicator.domain.model.IndUnitConversion;
import org.flowengine.indicator.domain.repository.IndUnitConversionRepository;
import org.flowengine.indicator.infrastructure.mapper.IndUnitConversionMapper;
import org.flowengine.indicator.infrastructure.persistence.IndUnitConversionPO;
import org.flowengine.indicator.infrastructure.persistence.converter.IndGovernanceConverter;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 20261115-chenweihua
 * 单位换算仓储实现。全局配置按 id 升序（种子插入序）。
 */
@RequiredArgsConstructor
@Repository
public class IndUnitConversionRepositoryImpl implements IndUnitConversionRepository {

    private final IndUnitConversionMapper mapper;

    @Override
    public List<IndUnitConversion> findAll() {
        LambdaQueryWrapper<IndUnitConversionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(IndUnitConversionPO::getId);
        return mapper.selectList(wrapper).stream().map(IndGovernanceConverter::toUnitConversion).toList();
    }
}
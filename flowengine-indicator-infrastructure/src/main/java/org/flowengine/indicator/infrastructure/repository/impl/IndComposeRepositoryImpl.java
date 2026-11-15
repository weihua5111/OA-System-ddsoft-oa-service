package org.flowengine.indicator.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.indicator.domain.model.IndComposeRow;
import org.flowengine.indicator.domain.repository.IndComposeRepository;
import org.flowengine.indicator.infrastructure.mapper.IndComposeMapper;
import org.flowengine.indicator.infrastructure.persistence.IndComposePO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 20261115-chenweihua
 * 构成仓储实现。按 sort_no 升序返回存储行，分组装配在应用层。
 */
@RequiredArgsConstructor
@Repository
public class IndComposeRepositoryImpl implements IndComposeRepository {

    private final IndComposeMapper mapper;

    @Override
    public List<IndComposeRow> findByIndicatorId(String indicatorId) {
        LambdaQueryWrapper<IndComposePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(IndComposePO::getIndicatorId, indicatorId)
            .orderByAsc(IndComposePO::getSortNo);
        return mapper.selectList(wrapper).stream().map(po -> {
            IndComposeRow row = new IndComposeRow();
            row.setComposeType(po.getComposeType());
            row.setNote(po.getNote());
            row.setItemName(po.getItemName());
            row.setRatio(po.getRatio() != null ? po.getRatio().doubleValue() : 0);
            row.setSortNo(po.getSortNo() != null ? po.getSortNo() : 0);
            return row;
        }).toList();
    }
}
package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.entity.FePartnerPriceChange;
import org.flowengine.partner.domain.repository.FePartnerPriceChangeRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPriceChangePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPriceChangeConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPriceChangeMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 价格变更申请仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：变更单只经动作产生与流转，无通用 CRUD、无逻辑删入口。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerPriceChangeRepositoryImpl implements FePartnerPriceChangeRepository {

    private final FePartnerPriceChangeMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String PENDING = "pending";

    @Override
    public FePartnerPriceChange selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPriceChangePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPriceChangePO::getId, id)
                .eq(FePartnerPriceChangePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPriceChangeConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerPriceChange> selectByPriceId(Long priceId) {
        if (priceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerPriceChangePO> wrapper = new LambdaQueryWrapper<FePartnerPriceChangePO>()
                .eq(FePartnerPriceChangePO::getPriceId, priceId)
                .eq(FePartnerPriceChangePO::getDelFlag, NOT_DELETED)
                .orderByDesc(FePartnerPriceChangePO::getAppliedAt)
                .orderByDesc(FePartnerPriceChangePO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerPriceChangeConverter::toDomain).toList();
    }

    @Override
    public long countPendingByPriceIdAndField(Long priceId, String field) {
        if (priceId == null || field == null || field.isBlank()) {
            return 0L;
        }
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerPriceChangePO>()
                .eq(FePartnerPriceChangePO::getPriceId, priceId)
                .eq(FePartnerPriceChangePO::getField, field)
                .eq(FePartnerPriceChangePO::getStatus, PENDING)
                .eq(FePartnerPriceChangePO::getDelFlag, NOT_DELETED));
        return count == null ? 0L : count;
    }

    @Override
    public Long insert(FePartnerPriceChange entity) {
        FePartnerPriceChangePO po = FePartnerPriceChangeConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerPriceChange entity) {
        return mapper.updateById(FePartnerPriceChangeConverter.toPO(entity));
    }
}
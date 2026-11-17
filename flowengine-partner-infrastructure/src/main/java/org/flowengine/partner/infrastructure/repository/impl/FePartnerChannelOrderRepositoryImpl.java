package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.entity.FePartnerChannelOrder;
import org.flowengine.partner.domain.repository.FePartnerChannelOrderRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerChannelOrderPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerChannelOrderConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerChannelOrderMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

/**
 * 渠道订单仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：金额合计在 Java 侧 reduce（零裸 SQL 纪律），订单量级下可接受。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerChannelOrderRepositoryImpl implements FePartnerChannelOrderRepository {

    private final FePartnerChannelOrderMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String OPEN = "open";

    @Override
    public FePartnerChannelOrder selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerChannelOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerChannelOrderPO::getId, id)
                .eq(FePartnerChannelOrderPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerChannelOrderConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerChannelOrder> selectByAuthIdAndSettleStatus(Long authId, String settleStatus) {
        if (authId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerChannelOrderPO> wrapper = new LambdaQueryWrapper<FePartnerChannelOrderPO>()
                .eq(FePartnerChannelOrderPO::getAuthId, authId)
                .eq(settleStatus != null && !settleStatus.isBlank(), FePartnerChannelOrderPO::getSettleStatus, settleStatus)
                .eq(FePartnerChannelOrderPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FePartnerChannelOrderPO::getCreateTime)
                .orderByDesc(FePartnerChannelOrderPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerChannelOrderConverter::toDomain).toList();
    }

    @Override
    public BigDecimal sumOpenAmountByPartnerId(Long partnerId) {
        if (partnerId == null) {
            return BigDecimal.ZERO;
        }
        LambdaQueryWrapper<FePartnerChannelOrderPO> wrapper = new LambdaQueryWrapper<FePartnerChannelOrderPO>()
                .eq(FePartnerChannelOrderPO::getPartnerId, partnerId)
                .eq(FePartnerChannelOrderPO::getSettleStatus, OPEN)
                .eq(FePartnerChannelOrderPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream()
                .map(FePartnerChannelOrderPO::getAmount)
                .filter(a -> a != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public long countAll() {
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerChannelOrderPO>()
                .eq(FePartnerChannelOrderPO::getDelFlag, NOT_DELETED));
        return count == null ? 0L : count;
    }

    @Override
    public Long insert(FePartnerChannelOrder entity) {
        FePartnerChannelOrderPO po = FePartnerChannelOrderConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerChannelOrder entity) {
        return mapper.updateById(FePartnerChannelOrderConverter.toPO(entity));
    }
}
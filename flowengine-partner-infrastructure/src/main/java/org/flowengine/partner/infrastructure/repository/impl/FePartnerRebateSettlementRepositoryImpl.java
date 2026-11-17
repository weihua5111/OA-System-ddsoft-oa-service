package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRebateSettlement;
import org.flowengine.partner.domain.query.FePartnerRebateSettlementQuery;
import org.flowengine.partner.domain.repository.FePartnerRebateSettlementRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerRebateSettlementPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerRebateSettlementConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerRebateSettlementMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 返利结算单仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerRebateSettlementRepositoryImpl implements FePartnerRebateSettlementRepository {

    private final FePartnerRebateSettlementMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerRebateSettlementPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("dealer", FePartnerRebateSettlementPO::getDealer),
            Map.entry("policy", FePartnerRebateSettlementPO::getPolicy),
            Map.entry("period", FePartnerRebateSettlementPO::getPeriod),
            Map.entry("base", FePartnerRebateSettlementPO::getBase),
            Map.entry("rate", FePartnerRebateSettlementPO::getRate),
            Map.entry("amount", FePartnerRebateSettlementPO::getAmount),
            Map.entry("status", FePartnerRebateSettlementPO::getStatus),
            Map.entry("createTime", FePartnerRebateSettlementPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerRebateSettlement> selectPage(int pageNum, int pageSize, FePartnerRebateSettlementQuery query) {
        LambdaQueryWrapper<FePartnerRebateSettlementPO> wrapper = new LambdaQueryWrapper<FePartnerRebateSettlementPO>()
                .eq(FePartnerRebateSettlementPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerRebateSettlementPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerRebateSettlementPO::getDeptId, query.getDeptId())
                .eq(StringUtils.isNotBlank(query.getPeriod()), FePartnerRebateSettlementPO::getPeriod, query.getPeriod())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerRebateSettlementPO::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerRebateSettlementPO::getDealer, query.getKeyword())
                        .or().like(FePartnerRebateSettlementPO::getPolicy, query.getKeyword()));
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerRebateSettlementPO::getId, FePartnerRebateSettlementPO::getCreateTime);
        Page<FePartnerRebateSettlementPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerRebateSettlementConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FePartnerRebateSettlement> selectByDealer(String dealer) {
        if (dealer == null || dealer.isBlank()) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerRebateSettlementPO> wrapper = new LambdaQueryWrapper<FePartnerRebateSettlementPO>()
                .eq(FePartnerRebateSettlementPO::getDealer, dealer)
                .eq(FePartnerRebateSettlementPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FePartnerRebateSettlementPO::getCreateTime)
                .orderByDesc(FePartnerRebateSettlementPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerRebateSettlementConverter::toDomain).toList();
    }

    @Override
    public FePartnerRebateSettlement selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerRebateSettlementPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerRebateSettlementPO::getId, id)
                .eq(FePartnerRebateSettlementPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerRebateSettlementConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerRebateSettlement entity) {
        FePartnerRebateSettlementPO po = FePartnerRebateSettlementConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerRebateSettlement entity) {
        return mapper.updateById(FePartnerRebateSettlementConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerRebateSettlementPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerRebateSettlementPO::getId, ids)
                .eq(FePartnerRebateSettlementPO::getDelFlag, NOT_DELETED)
                .set(FePartnerRebateSettlementPO::getDelFlag, DELETED)
                .set(FePartnerRebateSettlementPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}

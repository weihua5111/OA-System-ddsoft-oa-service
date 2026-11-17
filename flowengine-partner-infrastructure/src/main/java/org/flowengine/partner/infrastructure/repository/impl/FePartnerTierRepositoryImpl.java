package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTier;
import org.flowengine.partner.domain.query.FePartnerTierQuery;
import org.flowengine.partner.domain.repository.FePartnerTierRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerTierPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerTierConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerTierMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 伙伴 Kraljic 分层仓储实现。
 * 20261116-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）。
 * 列表收敛 partner_id IN (可访问伙伴集合)：scopePartnerIds 为 null 时不收敛（超管 all）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerTierRepositoryImpl implements FePartnerTierRepository {

    private final FePartnerTierMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerTierPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("spendAmount", FePartnerTierPO::getSpendAmount),
            Map.entry("riskLevel", FePartnerTierPO::getRiskLevel),
            Map.entry("updateTime", FePartnerTierPO::getUpdateTime)
    );

    @Override
    public FePartnerTier selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerTierPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerTierPO::getId, id)
                .eq(FePartnerTierPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerTierConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerTier> selectPage(int pageNum, int pageSize, FePartnerTierQuery query,
                                                List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerTierPO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerTierPO::getId, FePartnerTierPO::getCreateTime);
        Page<FePartnerTierPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerTierConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerTier entity) {
        FePartnerTierPO po = FePartnerTierConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerTier entity) {
        return mapper.updateById(FePartnerTierConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerTierPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerTierPO::getId, ids)
                .eq(FePartnerTierPO::getDelFlag, NOT_DELETED)
                .set(FePartnerTierPO::getDelFlag, DELETED)
                .set(FePartnerTierPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<FePartnerTier> selectByPartnerId(Long partnerId) {
        if (partnerId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerTierPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerTierPO::getPartnerId, partnerId)
                .eq(FePartnerTierPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerTierPO::getCreateTime)
                .orderByAsc(FePartnerTierPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerTierConverter::toDomain).toList();
    }

    @Override
    public List<FePartnerTier> selectByPartnerIds(List<Long> partnerIds) {
        if (partnerIds != null && partnerIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerTierPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerTierPO::getDelFlag, NOT_DELETED)
                .in(partnerIds != null, FePartnerTierPO::getPartnerId, partnerIds)
                .orderByAsc(FePartnerTierPO::getCreateTime)
                .orderByAsc(FePartnerTierPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerTierConverter::toDomain).toList();
    }

    private LambdaQueryWrapper<FePartnerTierPO> buildWrapper(FePartnerTierQuery query, List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerTierPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerTierPO::getDelFlag, NOT_DELETED);
        wrapper.in(scopePartnerIds != null, FePartnerTierPO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerTierPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getRoleType()), FePartnerTierPO::getRoleType, query.getRoleType())
                .eq(StringUtils.isNotBlank(query.getQuadrant()), FePartnerTierPO::getQuadrant, query.getQuadrant())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerTierPO::getTierName, query.getKeyword())
                        .or().like(FePartnerTierPO::getTierCode, query.getKeyword())
                        .or().like(FePartnerTierPO::getOwner, query.getKeyword()));
        return wrapper;
    }
}

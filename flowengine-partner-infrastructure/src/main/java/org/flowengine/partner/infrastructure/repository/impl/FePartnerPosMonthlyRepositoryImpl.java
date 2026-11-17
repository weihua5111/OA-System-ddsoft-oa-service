package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPosMonthly;
import org.flowengine.partner.domain.query.FePartnerPosMonthlyQuery;
import org.flowengine.partner.domain.repository.FePartnerPosMonthlyRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPosMonthlyPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPosMonthlyConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPosMonthlyMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * POS 月度汇总仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：父伙伴 owner 档子资源，列表收敛 partner_id IN (可访问伙伴集合)；
 * 默认序 month DESC（最近月份在前）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerPosMonthlyRepositoryImpl implements FePartnerPosMonthlyRepository {

    private final FePartnerPosMonthlyMapper mapper;

    private static final String NOT_DELETED = "0";

    private static final Map<String, SFunction<FePartnerPosMonthlyPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("month", FePartnerPosMonthlyPO::getMonth),
            Map.entry("sellIn", FePartnerPosMonthlyPO::getSellIn),
            Map.entry("sellOut", FePartnerPosMonthlyPO::getSellOut),
            Map.entry("returns", FePartnerPosMonthlyPO::getReturns)
    );

    @Override
    public FePartnerPosMonthly selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPosMonthlyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPosMonthlyPO::getId, id)
                .eq(FePartnerPosMonthlyPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPosMonthlyConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerPosMonthly> selectPage(int pageNum, int pageSize, FePartnerPosMonthlyQuery query,
                                                      List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerPosMonthlyPO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerPosMonthlyPO::getId, FePartnerPosMonthlyPO::getMonth);
        Page<FePartnerPosMonthlyPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerPosMonthlyConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPosMonthly selectByPartnerIdAndMonth(Long partnerId, String month) {
        if (partnerId == null || month == null || month.isBlank()) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPosMonthlyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPosMonthlyPO::getPartnerId, partnerId)
                .eq(FePartnerPosMonthlyPO::getMonth, month)
                .eq(FePartnerPosMonthlyPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPosMonthlyConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerPosMonthly entity) {
        FePartnerPosMonthlyPO po = FePartnerPosMonthlyConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerPosMonthly entity) {
        return mapper.updateById(FePartnerPosMonthlyConverter.toPO(entity));
    }

    private LambdaQueryWrapper<FePartnerPosMonthlyPO> buildWrapper(FePartnerPosMonthlyQuery query,
                                                                   List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerPosMonthlyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPosMonthlyPO::getDelFlag, NOT_DELETED);
        wrapper.in(scopePartnerIds != null, FePartnerPosMonthlyPO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerPosMonthlyPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getMonth()), FePartnerPosMonthlyPO::getMonth, query.getMonth());
        return wrapper;
    }
}
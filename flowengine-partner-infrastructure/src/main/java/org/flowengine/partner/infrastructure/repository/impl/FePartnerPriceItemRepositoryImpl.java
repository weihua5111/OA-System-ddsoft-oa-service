package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceItem;
import org.flowengine.partner.domain.query.FePartnerPriceItemQuery;
import org.flowengine.partner.domain.repository.FePartnerPriceItemRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPriceItemPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPriceItemConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPriceItemMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * 价盘仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：company 档，无归属列、分页不做 scope 收敛。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerPriceItemRepositoryImpl implements FePartnerPriceItemRepository {

    private final FePartnerPriceItemMapper mapper;

    private static final String NOT_DELETED = "0";

    private static final Map<String, SFunction<FePartnerPriceItemPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("sku", FePartnerPriceItemPO::getSku),
            Map.entry("standardPrice", FePartnerPriceItemPO::getStandardPrice),
            Map.entry("channelPrice", FePartnerPriceItemPO::getChannelPrice),
            Map.entry("authPrice", FePartnerPriceItemPO::getAuthPrice),
            Map.entry("effectiveFrom", FePartnerPriceItemPO::getEffectiveFrom),
            Map.entry("effectiveTo", FePartnerPriceItemPO::getEffectiveTo),
            Map.entry("createTime", FePartnerPriceItemPO::getCreateTime)
    );

    @Override
    public FePartnerPriceItem selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPriceItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPriceItemPO::getId, id)
                .eq(FePartnerPriceItemPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPriceItemConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerPriceItem> selectPage(int pageNum, int pageSize, FePartnerPriceItemQuery query) {
        LambdaQueryWrapper<FePartnerPriceItemPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerPriceItemPO::getId, FePartnerPriceItemPO::getCreateTime);
        Page<FePartnerPriceItemPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerPriceItemConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPriceItem selectBySku(String sku) {
        if (sku == null || sku.isBlank()) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPriceItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPriceItemPO::getSku, sku)
                .eq(FePartnerPriceItemPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPriceItemConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public long countBySku(String sku) {
        if (sku == null || sku.isBlank()) {
            return 0L;
        }
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerPriceItemPO>()
                .eq(FePartnerPriceItemPO::getSku, sku)
                .eq(FePartnerPriceItemPO::getDelFlag, NOT_DELETED));
        return count == null ? 0L : count;
    }

    @Override
    public List<FePartnerPriceItem> selectAll() {
        LambdaQueryWrapper<FePartnerPriceItemPO> wrapper = new LambdaQueryWrapper<FePartnerPriceItemPO>()
                .eq(FePartnerPriceItemPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerPriceItemPO::getSku)
                .orderByAsc(FePartnerPriceItemPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerPriceItemConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerPriceItem entity) {
        FePartnerPriceItemPO po = FePartnerPriceItemConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerPriceItem entity) {
        return mapper.updateById(FePartnerPriceItemConverter.toPO(entity));
    }

    private LambdaQueryWrapper<FePartnerPriceItemPO> buildWrapper(FePartnerPriceItemQuery query) {
        LambdaQueryWrapper<FePartnerPriceItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPriceItemPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getCategory()), FePartnerPriceItemPO::getCategory, query.getCategory())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerPriceItemPO::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerPriceItemPO::getSku, query.getKeyword())
                        .or().like(FePartnerPriceItemPO::getProduct, query.getKeyword()));
        return wrapper;
    }
}
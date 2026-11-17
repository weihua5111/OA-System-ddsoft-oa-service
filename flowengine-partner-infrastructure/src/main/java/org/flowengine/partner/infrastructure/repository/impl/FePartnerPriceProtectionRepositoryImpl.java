package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceProtection;
import org.flowengine.partner.domain.query.FePartnerPriceProtectionQuery;
import org.flowengine.partner.domain.repository.FePartnerPriceProtectionRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPriceProtectionPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPriceProtectionConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPriceProtectionMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 价格保护申请仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：列表 owner 收敛；成本聚合 selectAll 为公司全量。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerPriceProtectionRepositoryImpl implements FePartnerPriceProtectionRepository {

    private final FePartnerPriceProtectionMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerPriceProtectionPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("partnerId", FePartnerPriceProtectionPO::getPartnerId),
            Map.entry("period", FePartnerPriceProtectionPO::getPeriod),
            Map.entry("sku", FePartnerPriceProtectionPO::getSku),
            Map.entry("product", FePartnerPriceProtectionPO::getProduct),
            Map.entry("stockQty", FePartnerPriceProtectionPO::getStockQty),
            Map.entry("diffAmount", FePartnerPriceProtectionPO::getDiffAmount),
            Map.entry("status", FePartnerPriceProtectionPO::getStatus),
            Map.entry("applyTime", FePartnerPriceProtectionPO::getApplyTime),
            Map.entry("createTime", FePartnerPriceProtectionPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerPriceProtection> selectPage(int pageNum, int pageSize, FePartnerPriceProtectionQuery query) {
        LambdaQueryWrapper<FePartnerPriceProtectionPO> wrapper = new LambdaQueryWrapper<FePartnerPriceProtectionPO>()
                .eq(FePartnerPriceProtectionPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerPriceProtectionPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerPriceProtectionPO::getDeptId, query.getDeptId())
                .eq(query.getPartnerId() != null, FePartnerPriceProtectionPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getPeriod()), FePartnerPriceProtectionPO::getPeriod, query.getPeriod())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerPriceProtectionPO::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerPriceProtectionPO::getSku, query.getKeyword())
                        .or().like(FePartnerPriceProtectionPO::getProduct, query.getKeyword()));
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerPriceProtectionPO::getId, FePartnerPriceProtectionPO::getCreateTime);
        Page<FePartnerPriceProtectionPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerPriceProtectionConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPriceProtection selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPriceProtectionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPriceProtectionPO::getId, id)
                .eq(FePartnerPriceProtectionPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPriceProtectionConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerPriceProtection> selectAll() {
        LambdaQueryWrapper<FePartnerPriceProtectionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPriceProtectionPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerPriceProtectionPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerPriceProtectionConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerPriceProtection entity) {
        FePartnerPriceProtectionPO po = FePartnerPriceProtectionConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerPriceProtection entity) {
        return mapper.updateById(FePartnerPriceProtectionConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerPriceProtectionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerPriceProtectionPO::getId, ids)
                .eq(FePartnerPriceProtectionPO::getDelFlag, NOT_DELETED)
                .set(FePartnerPriceProtectionPO::getDelFlag, DELETED)
                .set(FePartnerPriceProtectionPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}

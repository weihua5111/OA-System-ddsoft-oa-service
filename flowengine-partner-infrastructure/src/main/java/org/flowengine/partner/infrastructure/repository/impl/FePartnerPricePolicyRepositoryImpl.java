package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPricePolicy;
import org.flowengine.partner.domain.repository.FePartnerPricePolicyRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPricePolicyPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPricePolicyConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPricePolicyMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 价格政策仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：company 档（价格政策跨分公司统一），无归属列、分页不做 scope 收敛。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerPricePolicyRepositoryImpl implements FePartnerPricePolicyRepository {

    private final FePartnerPricePolicyMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerPricePolicyPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("product", FePartnerPricePolicyPO::getProduct),
            Map.entry("factory", FePartnerPricePolicyPO::getFactory),
            Map.entry("wholesale", FePartnerPricePolicyPO::getWholesale),
            Map.entry("distribution", FePartnerPricePolicyPO::getDistribution),
            Map.entry("retail", FePartnerPricePolicyPO::getRetail),
            Map.entry("minPrice", FePartnerPricePolicyPO::getMinPrice),
            Map.entry("createTime", FePartnerPricePolicyPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerPricePolicy> page(Integer pageNum, Integer pageSize, String keyword,
                                                 String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerPricePolicyPO> wrapper = new LambdaQueryWrapper<FePartnerPricePolicyPO>()
                .eq(FePartnerPricePolicyPO::getDelFlag, NOT_DELETED)
                .like(StringUtils.isNotBlank(keyword), FePartnerPricePolicyPO::getProduct, keyword);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
                FePartnerPricePolicyPO::getId, FePartnerPricePolicyPO::getCreateTime);
        Page<FePartnerPricePolicyPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerPricePolicyConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPricePolicy selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPricePolicyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPricePolicyPO::getId, id)
                .eq(FePartnerPricePolicyPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPricePolicyConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerPricePolicy entity) {
        FePartnerPricePolicyPO po = FePartnerPricePolicyConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerPricePolicy entity) {
        return mapper.updateById(FePartnerPricePolicyConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerPricePolicyPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerPricePolicyPO::getId, ids)
                .eq(FePartnerPricePolicyPO::getDelFlag, NOT_DELETED)
                .set(FePartnerPricePolicyPO::getDelFlag, DELETED)
                .set(FePartnerPricePolicyPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
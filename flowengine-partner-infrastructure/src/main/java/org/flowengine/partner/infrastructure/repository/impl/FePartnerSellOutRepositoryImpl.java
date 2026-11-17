package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSellOut;
import org.flowengine.partner.domain.repository.FePartnerSellOutRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerSellOutPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerSellOutConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerSellOutMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 动销汇总仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerSellOutRepositoryImpl implements FePartnerSellOutRepository {

    private final FePartnerSellOutMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerSellOutPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("dealer", FePartnerSellOutPO::getDealer),
            Map.entry("period", FePartnerSellOutPO::getPeriod),
            Map.entry("sku", FePartnerSellOutPO::getSku),
            Map.entry("sold", FePartnerSellOutPO::getSold),
            Map.entry("amount", FePartnerSellOutPO::getAmount),
            Map.entry("createTime", FePartnerSellOutPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerSellOut> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                             String keyword, String period, String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerSellOutPO> wrapper = new LambdaQueryWrapper<FePartnerSellOutPO>()
                .eq(FePartnerSellOutPO::getDelFlag, NOT_DELETED)
                .eq(ownerId != null, FePartnerSellOutPO::getOwnerId, ownerId)
                .eq(deptId != null, FePartnerSellOutPO::getDeptId, deptId)
                .eq(StringUtils.isNotBlank(period), FePartnerSellOutPO::getPeriod, period)
                .and(StringUtils.isNotBlank(keyword), w -> w
                        .like(FePartnerSellOutPO::getDealer, keyword)
                        .or().like(FePartnerSellOutPO::getSku, keyword));
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
                FePartnerSellOutPO::getId, FePartnerSellOutPO::getCreateTime);
        Page<FePartnerSellOutPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerSellOutConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerSellOut selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerSellOutPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerSellOutPO::getId, id)
                .eq(FePartnerSellOutPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerSellOutConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerSellOut entity) {
        FePartnerSellOutPO po = FePartnerSellOutConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerSellOut entity) {
        return mapper.updateById(FePartnerSellOutConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerSellOutPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerSellOutPO::getId, ids)
                .eq(FePartnerSellOutPO::getDelFlag, NOT_DELETED)
                .set(FePartnerSellOutPO::getDelFlag, DELETED)
                .set(FePartnerSellOutPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
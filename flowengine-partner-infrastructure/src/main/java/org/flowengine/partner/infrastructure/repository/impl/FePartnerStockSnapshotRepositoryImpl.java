package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerStockSnapshot;
import org.flowengine.partner.domain.query.FePartnerStockSnapshotQuery;
import org.flowengine.partner.domain.repository.FePartnerStockSnapshotRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerStockSnapshotPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerStockSnapshotConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerStockSnapshotMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 渠道库存快照仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerStockSnapshotRepositoryImpl implements FePartnerStockSnapshotRepository {

    private final FePartnerStockSnapshotMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerStockSnapshotPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("partnerId", FePartnerStockSnapshotPO::getPartnerId),
            Map.entry("period", FePartnerStockSnapshotPO::getPeriod),
            Map.entry("sku", FePartnerStockSnapshotPO::getSku),
            Map.entry("product", FePartnerStockSnapshotPO::getProduct),
            Map.entry("qty", FePartnerStockSnapshotPO::getQty),
            Map.entry("stockValue", FePartnerStockSnapshotPO::getStockValue),
            Map.entry("agedDays", FePartnerStockSnapshotPO::getAgedDays),
            Map.entry("createTime", FePartnerStockSnapshotPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerStockSnapshot> selectPage(int pageNum, int pageSize, FePartnerStockSnapshotQuery query) {
        LambdaQueryWrapper<FePartnerStockSnapshotPO> wrapper = new LambdaQueryWrapper<FePartnerStockSnapshotPO>()
                .eq(FePartnerStockSnapshotPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerStockSnapshotPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerStockSnapshotPO::getDeptId, query.getDeptId())
                .eq(query.getPartnerId() != null, FePartnerStockSnapshotPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getPeriod()), FePartnerStockSnapshotPO::getPeriod, query.getPeriod())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerStockSnapshotPO::getSku, query.getKeyword())
                        .or().like(FePartnerStockSnapshotPO::getProduct, query.getKeyword()));
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerStockSnapshotPO::getId, FePartnerStockSnapshotPO::getCreateTime);
        Page<FePartnerStockSnapshotPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerStockSnapshotConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerStockSnapshot selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerStockSnapshotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerStockSnapshotPO::getId, id)
                .eq(FePartnerStockSnapshotPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerStockSnapshotConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerStockSnapshot entity) {
        FePartnerStockSnapshotPO po = FePartnerStockSnapshotConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerStockSnapshot entity) {
        return mapper.updateById(FePartnerStockSnapshotConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerStockSnapshotPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerStockSnapshotPO::getId, ids)
                .eq(FePartnerStockSnapshotPO::getDelFlag, NOT_DELETED)
                .set(FePartnerStockSnapshotPO::getDelFlag, DELETED)
                .set(FePartnerStockSnapshotPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}

package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerStore;
import org.flowengine.partner.domain.repository.FePartnerStoreRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerStorePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerStoreConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerStoreMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 门店档案仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerStoreRepositoryImpl implements FePartnerStoreRepository {

    private final FePartnerStoreMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerStorePO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("dealer", FePartnerStorePO::getDealer),
            Map.entry("name", FePartnerStorePO::getName),
            Map.entry("city", FePartnerStorePO::getCity),
            Map.entry("area", FePartnerStorePO::getArea),
            Map.entry("createTime", FePartnerStorePO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerStore> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                           String keyword, String status, String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerStorePO> wrapper = new LambdaQueryWrapper<FePartnerStorePO>()
                .eq(FePartnerStorePO::getDelFlag, NOT_DELETED)
                .eq(ownerId != null, FePartnerStorePO::getOwnerId, ownerId)
                .eq(deptId != null, FePartnerStorePO::getDeptId, deptId)
                .eq(StringUtils.isNotBlank(status), FePartnerStorePO::getStatus, status)
                .and(StringUtils.isNotBlank(keyword), w -> w
                        .like(FePartnerStorePO::getDealer, keyword)
                        .or().like(FePartnerStorePO::getName, keyword)
                        .or().like(FePartnerStorePO::getCity, keyword));
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
                FePartnerStorePO::getId, FePartnerStorePO::getCreateTime);
        Page<FePartnerStorePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerStoreConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerStore selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerStorePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerStorePO::getId, id)
                .eq(FePartnerStorePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerStoreConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerStore entity) {
        FePartnerStorePO po = FePartnerStoreConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerStore entity) {
        return mapper.updateById(FePartnerStoreConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerStorePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerStorePO::getId, ids)
                .eq(FePartnerStorePO::getDelFlag, NOT_DELETED)
                .set(FePartnerStorePO::getDelFlag, DELETED)
                .set(FePartnerStorePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalAfterSales;
import org.flowengine.partner.domain.enums.PartnerPortalAfterSalesStatusEnum;
import org.flowengine.partner.domain.repository.FePartnerPortalAfterSalesRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalAfterSalesPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPortalAfterSalesConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPortalAfterSalesMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 门户售后仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 门户身份裁剪——selectPage 按 partnerId 过滤（非空时）。
 * existsOpenByOrderId 只认 submitted / approved，与前端 demo 的 OPEN_STATUS 同口径。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerPortalAfterSalesRepositoryImpl implements FePartnerPortalAfterSalesRepository {

    private final FePartnerPortalAfterSalesMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerPortalAfterSalesPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("createdAt", FePartnerPortalAfterSalesPO::getCreatedAt),
            Map.entry("handledAt", FePartnerPortalAfterSalesPO::getHandledAt),
            Map.entry("status", FePartnerPortalAfterSalesPO::getStatus),
            Map.entry("createTime", FePartnerPortalAfterSalesPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerPortalAfterSales> selectPage(int pageNum, int pageSize, Long partnerId) {
        LambdaQueryWrapper<FePartnerPortalAfterSalesPO> wrapper = new LambdaQueryWrapper<FePartnerPortalAfterSalesPO>()
                .eq(FePartnerPortalAfterSalesPO::getDelFlag, NOT_DELETED)
                .eq(partnerId != null, FePartnerPortalAfterSalesPO::getPartnerId, partnerId);
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerPortalAfterSalesPO::getId, FePartnerPortalAfterSalesPO::getCreateTime);
        Page<FePartnerPortalAfterSalesPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerPortalAfterSalesConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPortalAfterSales selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPortalAfterSalesPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPortalAfterSalesPO::getId, id)
                .eq(FePartnerPortalAfterSalesPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPortalAfterSalesConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public boolean existsOpenByOrderId(Long orderId) {
        if (orderId == null) {
            return false;
        }
        List<String> openStatus = List.of(PartnerPortalAfterSalesStatusEnum.SUBMITTED.getCode(),
                PartnerPortalAfterSalesStatusEnum.APPROVED.getCode());
        LambdaQueryWrapper<FePartnerPortalAfterSalesPO> wrapper = new LambdaQueryWrapper<FePartnerPortalAfterSalesPO>()
                .eq(FePartnerPortalAfterSalesPO::getOrderId, orderId)
                .eq(FePartnerPortalAfterSalesPO::getDelFlag, NOT_DELETED)
                .in(FePartnerPortalAfterSalesPO::getStatus, openStatus);
        return mapper.selectCount(wrapper) > 0;
    }

    @Override
    public Long insert(FePartnerPortalAfterSales entity) {
        FePartnerPortalAfterSalesPO po = FePartnerPortalAfterSalesConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerPortalAfterSales entity) {
        return mapper.updateById(FePartnerPortalAfterSalesConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerPortalAfterSalesPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerPortalAfterSalesPO::getId, ids)
                .eq(FePartnerPortalAfterSalesPO::getDelFlag, NOT_DELETED)
                .set(FePartnerPortalAfterSalesPO::getDelFlag, DELETED)
                .set(FePartnerPortalAfterSalesPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}

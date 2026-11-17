package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSellOrder;
import org.flowengine.partner.domain.repository.FePartnerSellOrderRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerSellOrderPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerSellOrderConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerSellOrderMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 销售订单仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerSellOrderRepositoryImpl implements FePartnerSellOrderRepository {

    private final FePartnerSellOrderMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerSellOrderPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("orderNo", FePartnerSellOrderPO::getOrderNo),
            Map.entry("dealer", FePartnerSellOrderPO::getDealer),
            Map.entry("amount", FePartnerSellOrderPO::getAmount),
            Map.entry("orderDate", FePartnerSellOrderPO::getOrderDate),
            Map.entry("createTime", FePartnerSellOrderPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerSellOrder> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                               String keyword, String status, String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerSellOrderPO> wrapper = new LambdaQueryWrapper<FePartnerSellOrderPO>()
                .eq(FePartnerSellOrderPO::getDelFlag, NOT_DELETED)
                .eq(ownerId != null, FePartnerSellOrderPO::getOwnerId, ownerId)
                .eq(deptId != null, FePartnerSellOrderPO::getDeptId, deptId)
                .eq(StringUtils.isNotBlank(status), FePartnerSellOrderPO::getStatus, status)
                .and(StringUtils.isNotBlank(keyword), w -> w
                        .like(FePartnerSellOrderPO::getOrderNo, keyword)
                        .or().like(FePartnerSellOrderPO::getDealer, keyword));
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
                FePartnerSellOrderPO::getId, FePartnerSellOrderPO::getCreateTime);
        Page<FePartnerSellOrderPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerSellOrderConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerSellOrder selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerSellOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerSellOrderPO::getId, id)
                .eq(FePartnerSellOrderPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerSellOrderConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerSellOrder entity) {
        FePartnerSellOrderPO po = FePartnerSellOrderConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerSellOrder entity) {
        return mapper.updateById(FePartnerSellOrderConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerSellOrderPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerSellOrderPO::getId, ids)
                .eq(FePartnerSellOrderPO::getDelFlag, NOT_DELETED)
                .set(FePartnerSellOrderPO::getDelFlag, DELETED)
                .set(FePartnerSellOrderPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
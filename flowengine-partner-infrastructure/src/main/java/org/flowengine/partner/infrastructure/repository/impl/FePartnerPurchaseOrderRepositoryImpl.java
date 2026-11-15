package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPurchaseOrder;
import org.flowengine.partner.domain.repository.FePartnerPurchaseOrderRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPurchaseOrderPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPurchaseOrderConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPurchaseOrderMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 采购订单仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerPurchaseOrderRepositoryImpl implements FePartnerPurchaseOrderRepository {

    private static final Map<String, SFunction<FePartnerPurchaseOrderPO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("poNo", FePartnerPurchaseOrderPO::getPoNo);
        SORT_WHITELIST.put("orderDate", FePartnerPurchaseOrderPO::getOrderDate);
        SORT_WHITELIST.put("promisedDate", FePartnerPurchaseOrderPO::getPromisedDate);
        SORT_WHITELIST.put("totalAmount", FePartnerPurchaseOrderPO::getTotalAmount);
        SORT_WHITELIST.put("status", FePartnerPurchaseOrderPO::getStatus);
    }

    private final FePartnerPurchaseOrderMapper mapper;

    @Override
    public PageResult<FePartnerPurchaseOrder> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                   String poNo, Long partnerId, String status, String buyer,
                                                   String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerPurchaseOrderPO> wrapper = new LambdaQueryWrapper<FePartnerPurchaseOrderPO>()
            .eq(FePartnerPurchaseOrderPO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerPurchaseOrderPO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerPurchaseOrderPO::getDeptId, deptId)
            .like(poNo != null && !poNo.isBlank(), FePartnerPurchaseOrderPO::getPoNo, poNo)
            .eq(partnerId != null, FePartnerPurchaseOrderPO::getPartnerId, partnerId)
            .eq(status != null && !status.isBlank(), FePartnerPurchaseOrderPO::getStatus, status)
            .like(buyer != null && !buyer.isBlank(), FePartnerPurchaseOrderPO::getBuyer, buyer);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerPurchaseOrderPO::getId, FePartnerPurchaseOrderPO::getOrderDate);
        IPage<FePartnerPurchaseOrderPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerPurchaseOrder> rows = page.getRecords().stream().map(FePartnerPurchaseOrderConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPurchaseOrder selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerPurchaseOrderPO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerPurchaseOrderPO>()
            .eq(FePartnerPurchaseOrderPO::getId, id)
            .eq(FePartnerPurchaseOrderPO::getDelFlag, "0"));
        return FePartnerPurchaseOrderConverter.toDomain(po);
    }

    @Override
    public int countByPoNo(String poNo) {
        // poNo 为 null 时统计全部有效行（系统编号 genNo 用）；eq(col, null) 会生成 = NULL 恒不命中
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerPurchaseOrderPO>()
            .eq(poNo != null, FePartnerPurchaseOrderPO::getPoNo, poNo)
            .eq(FePartnerPurchaseOrderPO::getDelFlag, "0"));
        return count == null ? 0 : count.intValue();
    }

    @Override
    public Long insert(FePartnerPurchaseOrder order) {
        FePartnerPurchaseOrderPO po = FePartnerPurchaseOrderConverter.toPO(order);
        mapper.insert(po);
        return po.getId();
    }

    @Override
    public int update(FePartnerPurchaseOrder order) {
        return mapper.updateById(FePartnerPurchaseOrderConverter.toPO(order));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerPurchaseOrderPO>()
            .set(FePartnerPurchaseOrderPO::getDelFlag, "1")
            .in(FePartnerPurchaseOrderPO::getId, ids)
            .eq(FePartnerPurchaseOrderPO::getDelFlag, "0"));
    }
}

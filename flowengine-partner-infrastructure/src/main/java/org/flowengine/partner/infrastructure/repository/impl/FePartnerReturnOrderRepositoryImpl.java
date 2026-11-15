package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerReturnOrder;
import org.flowengine.partner.domain.repository.FePartnerReturnOrderRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerReturnOrderPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerReturnOrderConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerReturnOrderMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 采购退货单仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerReturnOrderRepositoryImpl implements FePartnerReturnOrderRepository {

    private static final Map<String, SFunction<FePartnerReturnOrderPO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("retNo", FePartnerReturnOrderPO::getRetNo);
        SORT_WHITELIST.put("poNo", FePartnerReturnOrderPO::getPoNo);
        SORT_WHITELIST.put("supplier", FePartnerReturnOrderPO::getSupplier);
        SORT_WHITELIST.put("amount", FePartnerReturnOrderPO::getAmount);
    }

    private final FePartnerReturnOrderMapper mapper;

    @Override
    public PageResult<FePartnerReturnOrder> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                 String retNo, String poNo, String supplier, String status,
                                                 String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerReturnOrderPO> wrapper = new LambdaQueryWrapper<FePartnerReturnOrderPO>()
            .eq(FePartnerReturnOrderPO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerReturnOrderPO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerReturnOrderPO::getDeptId, deptId)
            .like(retNo != null && !retNo.isBlank(), FePartnerReturnOrderPO::getRetNo, retNo)
            .like(poNo != null && !poNo.isBlank(), FePartnerReturnOrderPO::getPoNo, poNo)
            .like(supplier != null && !supplier.isBlank(), FePartnerReturnOrderPO::getSupplier, supplier)
            .eq(status != null && !status.isBlank(), FePartnerReturnOrderPO::getStatus, status);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerReturnOrderPO::getId, FePartnerReturnOrderPO::getRetNo);
        IPage<FePartnerReturnOrderPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerReturnOrder> rows = page.getRecords().stream().map(FePartnerReturnOrderConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerReturnOrder selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerReturnOrderPO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerReturnOrderPO>()
            .eq(FePartnerReturnOrderPO::getId, id)
            .eq(FePartnerReturnOrderPO::getDelFlag, "0"));
        return FePartnerReturnOrderConverter.toDomain(po);
    }

    @Override
    public int countByRetNo(String retNo) {
        // retNo 为 null 时统计全部有效行（系统编号用）；eq(col, null) 会生成 = NULL 恒不命中
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerReturnOrderPO>()
            .eq(retNo != null, FePartnerReturnOrderPO::getRetNo, retNo)
            .eq(FePartnerReturnOrderPO::getDelFlag, "0"));
        return count == null ? 0 : count.intValue();
    }

    @Override
    public Long insert(FePartnerReturnOrder entity) {
        FePartnerReturnOrderPO persisted = FePartnerReturnOrderConverter.toPO(entity);
        mapper.insert(persisted);
        return persisted.getId();
    }

    @Override
    public int update(FePartnerReturnOrder entity) {
        return mapper.updateById(FePartnerReturnOrderConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerReturnOrderPO>()
            .set(FePartnerReturnOrderPO::getDelFlag, "1")
            .in(FePartnerReturnOrderPO::getId, ids)
            .eq(FePartnerReturnOrderPO::getDelFlag, "0"));
    }
}
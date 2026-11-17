package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerReconciliation;
import org.flowengine.partner.domain.repository.FePartnerReconciliationRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerReconciliationPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerReconciliationConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerReconciliationMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 对账单仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerReconciliationRepositoryImpl implements FePartnerReconciliationRepository {

    private static final Map<String, SFunction<FePartnerReconciliationPO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("recNo", FePartnerReconciliationPO::getRecNo);
        SORT_WHITELIST.put("supplier", FePartnerReconciliationPO::getSupplier);
        SORT_WHITELIST.put("period", FePartnerReconciliationPO::getPeriod);
        SORT_WHITELIST.put("amount", FePartnerReconciliationPO::getAmount);
    }

    private final FePartnerReconciliationMapper mapper;

    @Override
    public PageResult<FePartnerReconciliation> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                    String recNo, String supplier, String period, String status,
                                                    String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerReconciliationPO> wrapper = new LambdaQueryWrapper<FePartnerReconciliationPO>()
            .eq(FePartnerReconciliationPO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerReconciliationPO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerReconciliationPO::getDeptId, deptId)
            .like(recNo != null && !recNo.isBlank(), FePartnerReconciliationPO::getRecNo, recNo)
            .like(supplier != null && !supplier.isBlank(), FePartnerReconciliationPO::getSupplier, supplier)
            .eq(period != null && !period.isBlank(), FePartnerReconciliationPO::getPeriod, period)
            .eq(status != null && !status.isBlank(), FePartnerReconciliationPO::getStatus, status);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerReconciliationPO::getId, FePartnerReconciliationPO::getRecNo);
        IPage<FePartnerReconciliationPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerReconciliation> rows = page.getRecords().stream().map(FePartnerReconciliationConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FePartnerReconciliation> selectBySupplier(String supplier) {
        if (supplier == null || supplier.isBlank()) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerReconciliationPO> wrapper = new LambdaQueryWrapper<FePartnerReconciliationPO>()
                .eq(FePartnerReconciliationPO::getSupplier, supplier)
                .eq(FePartnerReconciliationPO::getDelFlag, "0")
                .orderByDesc(FePartnerReconciliationPO::getCreateTime)
                .orderByDesc(FePartnerReconciliationPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerReconciliationConverter::toDomain).toList();
    }

    @Override
    public FePartnerReconciliation selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerReconciliationPO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerReconciliationPO>()
            .eq(FePartnerReconciliationPO::getId, id)
            .eq(FePartnerReconciliationPO::getDelFlag, "0"));
        return FePartnerReconciliationConverter.toDomain(po);
    }

    @Override
    public int countByRecNo(String recNo) {
        // recNo 为 null 时统计全部有效行（系统编号用）；eq(col, null) 会生成 = NULL 恒不命中
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerReconciliationPO>()
            .eq(recNo != null, FePartnerReconciliationPO::getRecNo, recNo)
            .eq(FePartnerReconciliationPO::getDelFlag, "0"));
        return count == null ? 0 : count.intValue();
    }

    @Override
    public Long insert(FePartnerReconciliation entity) {
        FePartnerReconciliationPO persisted = FePartnerReconciliationConverter.toPO(entity);
        mapper.insert(persisted);
        return persisted.getId();
    }

    @Override
    public int update(FePartnerReconciliation entity) {
        return mapper.updateById(FePartnerReconciliationConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerReconciliationPO>()
            .set(FePartnerReconciliationPO::getDelFlag, "1")
            .in(FePartnerReconciliationPO::getId, ids)
            .eq(FePartnerReconciliationPO::getDelFlag, "0"));
    }
}
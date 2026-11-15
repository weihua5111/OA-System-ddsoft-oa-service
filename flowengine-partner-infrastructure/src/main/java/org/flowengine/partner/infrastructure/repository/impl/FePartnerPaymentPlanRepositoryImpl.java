package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPaymentPlan;
import org.flowengine.partner.domain.repository.FePartnerPaymentPlanRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPaymentPlanPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPaymentPlanConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPaymentPlanMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 付款申请仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerPaymentPlanRepositoryImpl implements FePartnerPaymentPlanRepository {

    private static final Map<String, SFunction<FePartnerPaymentPlanPO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("appliedAt", FePartnerPaymentPlanPO::getAppliedAt);
        SORT_WHITELIST.put("amount", FePartnerPaymentPlanPO::getAmount);
        SORT_WHITELIST.put("status", FePartnerPaymentPlanPO::getStatus);
    }

    private final FePartnerPaymentPlanMapper mapper;

    @Override
    public PageResult<FePartnerPaymentPlan> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                 Long invoiceId, Long partnerId, String status, String method,
                                                 String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerPaymentPlanPO> wrapper = new LambdaQueryWrapper<FePartnerPaymentPlanPO>()
            .eq(FePartnerPaymentPlanPO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerPaymentPlanPO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerPaymentPlanPO::getDeptId, deptId)
            .eq(invoiceId != null, FePartnerPaymentPlanPO::getInvoiceId, invoiceId)
            .eq(partnerId != null, FePartnerPaymentPlanPO::getPartnerId, partnerId)
            .eq(status != null && !status.isBlank(), FePartnerPaymentPlanPO::getStatus, status)
            .eq(method != null && !method.isBlank(), FePartnerPaymentPlanPO::getMethod, method);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerPaymentPlanPO::getId, FePartnerPaymentPlanPO::getAppliedAt);
        IPage<FePartnerPaymentPlanPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerPaymentPlan> rows = page.getRecords().stream().map(FePartnerPaymentPlanConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPaymentPlan selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerPaymentPlanPO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerPaymentPlanPO>()
            .eq(FePartnerPaymentPlanPO::getId, id)
            .eq(FePartnerPaymentPlanPO::getDelFlag, "0"));
        return FePartnerPaymentPlanConverter.toDomain(po);
    }

    @Override
    public List<FePartnerPaymentPlan> selectByInvoiceId(Long invoiceId) {
        if (invoiceId == null) {
            return List.of();
        }
        return mapper.selectList(new LambdaQueryWrapper<FePartnerPaymentPlanPO>()
                .eq(FePartnerPaymentPlanPO::getInvoiceId, invoiceId)
                .eq(FePartnerPaymentPlanPO::getDelFlag, "0")
                .orderByDesc(FePartnerPaymentPlanPO::getAppliedAt)
                .orderByDesc(FePartnerPaymentPlanPO::getId))
            .stream().map(FePartnerPaymentPlanConverter::toDomain).toList();
    }

    @Override
    public List<FePartnerPaymentPlan> selectByScope(Long ownerId, Long deptId) {
        return mapper.selectList(new LambdaQueryWrapper<FePartnerPaymentPlanPO>()
                .eq(FePartnerPaymentPlanPO::getDelFlag, "0")
                .eq(ownerId != null, FePartnerPaymentPlanPO::getOwnerId, ownerId)
                .eq(deptId != null, FePartnerPaymentPlanPO::getDeptId, deptId)
                .orderByDesc(FePartnerPaymentPlanPO::getAppliedAt)
                .orderByDesc(FePartnerPaymentPlanPO::getId))
            .stream().map(FePartnerPaymentPlanConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerPaymentPlan payment) {
        FePartnerPaymentPlanPO po = FePartnerPaymentPlanConverter.toPO(payment);
        mapper.insert(po);
        return po.getId();
    }

    @Override
    public int update(FePartnerPaymentPlan payment) {
        return mapper.updateById(FePartnerPaymentPlanConverter.toPO(payment));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerPaymentPlanPO>()
            .set(FePartnerPaymentPlanPO::getDelFlag, "1")
            .in(FePartnerPaymentPlanPO::getId, ids)
            .eq(FePartnerPaymentPlanPO::getDelFlag, "0"));
    }

    @Override
    public int deleteByInvoiceId(Long invoiceId) {
        if (invoiceId == null) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerPaymentPlanPO>()
            .set(FePartnerPaymentPlanPO::getDelFlag, "1")
            .eq(FePartnerPaymentPlanPO::getInvoiceId, invoiceId)
            .eq(FePartnerPaymentPlanPO::getDelFlag, "0"));
    }
}
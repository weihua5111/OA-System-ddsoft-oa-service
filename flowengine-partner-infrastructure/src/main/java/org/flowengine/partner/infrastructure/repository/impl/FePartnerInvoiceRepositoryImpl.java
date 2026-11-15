package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerInvoice;
import org.flowengine.partner.domain.repository.FePartnerInvoiceRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerInvoicePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerInvoiceConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerInvoiceMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 发票仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerInvoiceRepositoryImpl implements FePartnerInvoiceRepository {

    private static final Map<String, SFunction<FePartnerInvoicePO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("invoiceNo", FePartnerInvoicePO::getInvoiceNo);
        SORT_WHITELIST.put("invoiceDate", FePartnerInvoicePO::getInvoiceDate);
        SORT_WHITELIST.put("qty", FePartnerInvoicePO::getQty);
        SORT_WHITELIST.put("status", FePartnerInvoicePO::getStatus);
    }

    private final FePartnerInvoiceMapper mapper;

    @Override
    public PageResult<FePartnerInvoice> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                             String invoiceNo, Long partnerId, String poNo, String status,
                                             String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerInvoicePO> wrapper = new LambdaQueryWrapper<FePartnerInvoicePO>()
            .eq(FePartnerInvoicePO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerInvoicePO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerInvoicePO::getDeptId, deptId)
            .like(invoiceNo != null && !invoiceNo.isBlank(), FePartnerInvoicePO::getInvoiceNo, invoiceNo)
            .eq(partnerId != null, FePartnerInvoicePO::getPartnerId, partnerId)
            .eq(poNo != null && !poNo.isBlank(), FePartnerInvoicePO::getPoNo, poNo)
            .eq(status != null && !status.isBlank(), FePartnerInvoicePO::getStatus, status);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerInvoicePO::getId, FePartnerInvoicePO::getInvoiceDate);
        IPage<FePartnerInvoicePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerInvoice> rows = page.getRecords().stream().map(FePartnerInvoiceConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerInvoice selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerInvoicePO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerInvoicePO>()
            .eq(FePartnerInvoicePO::getId, id)
            .eq(FePartnerInvoicePO::getDelFlag, "0"));
        return FePartnerInvoiceConverter.toDomain(po);
    }

    @Override
    public int countByInvoiceNo(String invoiceNo) {
        // invoiceNo 为 null 时统计全部有效行；eq(col, null) 会生成 = NULL 恒不命中
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerInvoicePO>()
            .eq(invoiceNo != null, FePartnerInvoicePO::getInvoiceNo, invoiceNo)
            .eq(FePartnerInvoicePO::getDelFlag, "0"));
        return count == null ? 0 : count.intValue();
    }

    @Override
    public List<FePartnerInvoice> selectByScope(Long ownerId, Long deptId) {
        return mapper.selectList(new LambdaQueryWrapper<FePartnerInvoicePO>()
                .eq(FePartnerInvoicePO::getDelFlag, "0")
                .eq(ownerId != null, FePartnerInvoicePO::getOwnerId, ownerId)
                .eq(deptId != null, FePartnerInvoicePO::getDeptId, deptId)
                .orderByDesc(FePartnerInvoicePO::getInvoiceDate)
                .orderByDesc(FePartnerInvoicePO::getId))
            .stream().map(FePartnerInvoiceConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerInvoice invoice) {
        FePartnerInvoicePO po = FePartnerInvoiceConverter.toPO(invoice);
        mapper.insert(po);
        return po.getId();
    }

    @Override
    public int update(FePartnerInvoice invoice) {
        return mapper.updateById(FePartnerInvoiceConverter.toPO(invoice));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerInvoicePO>()
            .set(FePartnerInvoicePO::getDelFlag, "1")
            .in(FePartnerInvoicePO::getId, ids)
            .eq(FePartnerInvoicePO::getDelFlag, "0"));
    }
}
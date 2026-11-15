package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSettlementReceipt;
import org.flowengine.partner.domain.repository.FePartnerSettlementReceiptRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerSettlementReceiptPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerSettlementReceiptConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerSettlementReceiptMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 结算收货单参考仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerSettlementReceiptRepositoryImpl implements FePartnerSettlementReceiptRepository {

    private static final Map<String, SFunction<FePartnerSettlementReceiptPO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("receiptNo", FePartnerSettlementReceiptPO::getReceiptNo);
        SORT_WHITELIST.put("receiptDate", FePartnerSettlementReceiptPO::getReceiptDate);
        SORT_WHITELIST.put("qty", FePartnerSettlementReceiptPO::getQty);
    }

    private final FePartnerSettlementReceiptMapper mapper;

    @Override
    public PageResult<FePartnerSettlementReceipt> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                       String receiptNo, String poNo, Long partnerId,
                                                       String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerSettlementReceiptPO> wrapper = new LambdaQueryWrapper<FePartnerSettlementReceiptPO>()
            .eq(FePartnerSettlementReceiptPO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerSettlementReceiptPO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerSettlementReceiptPO::getDeptId, deptId)
            .like(receiptNo != null && !receiptNo.isBlank(), FePartnerSettlementReceiptPO::getReceiptNo, receiptNo)
            .eq(poNo != null && !poNo.isBlank(), FePartnerSettlementReceiptPO::getPoNo, poNo)
            .eq(partnerId != null, FePartnerSettlementReceiptPO::getPartnerId, partnerId);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerSettlementReceiptPO::getId, FePartnerSettlementReceiptPO::getReceiptDate);
        IPage<FePartnerSettlementReceiptPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerSettlementReceipt> rows = page.getRecords().stream().map(FePartnerSettlementReceiptConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerSettlementReceipt selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerSettlementReceiptPO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerSettlementReceiptPO>()
            .eq(FePartnerSettlementReceiptPO::getId, id)
            .eq(FePartnerSettlementReceiptPO::getDelFlag, "0"));
        return FePartnerSettlementReceiptConverter.toDomain(po);
    }

    @Override
    public FePartnerSettlementReceipt selectByReceiptNo(String receiptNo) {
        if (receiptNo == null || receiptNo.isBlank()) {
            return null;
        }
        FePartnerSettlementReceiptPO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerSettlementReceiptPO>()
            .eq(FePartnerSettlementReceiptPO::getReceiptNo, receiptNo)
            .eq(FePartnerSettlementReceiptPO::getDelFlag, "0")
            .orderByDesc(FePartnerSettlementReceiptPO::getId)
            .last("LIMIT 1"));
        return FePartnerSettlementReceiptConverter.toDomain(po);
    }

    @Override
    public int countByReceiptNo(String receiptNo) {
        // receiptNo 为 null 时统计全部有效行（系统编号 genNo 用）；eq(col, null) 会生成 = NULL 恒不命中
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerSettlementReceiptPO>()
            .eq(receiptNo != null, FePartnerSettlementReceiptPO::getReceiptNo, receiptNo)
            .eq(FePartnerSettlementReceiptPO::getDelFlag, "0"));
        return count == null ? 0 : count.intValue();
    }

    @Override
    public Long insert(FePartnerSettlementReceipt receipt) {
        FePartnerSettlementReceiptPO po = FePartnerSettlementReceiptConverter.toPO(receipt);
        mapper.insert(po);
        return po.getId();
    }

    @Override
    public int update(FePartnerSettlementReceipt receipt) {
        return mapper.updateById(FePartnerSettlementReceiptConverter.toPO(receipt));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerSettlementReceiptPO>()
            .set(FePartnerSettlementReceiptPO::getDelFlag, "1")
            .in(FePartnerSettlementReceiptPO::getId, ids)
            .eq(FePartnerSettlementReceiptPO::getDelFlag, "0"));
    }
}
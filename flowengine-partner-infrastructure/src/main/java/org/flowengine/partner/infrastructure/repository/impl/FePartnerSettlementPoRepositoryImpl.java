package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSettlementPo;
import org.flowengine.partner.domain.repository.FePartnerSettlementPoRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerSettlementPoPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerSettlementPoConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerSettlementPoMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 结算采购订单参考仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerSettlementPoRepositoryImpl implements FePartnerSettlementPoRepository {

    private static final Map<String, SFunction<FePartnerSettlementPoPO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("poNo", FePartnerSettlementPoPO::getPoNo);
        SORT_WHITELIST.put("poDate", FePartnerSettlementPoPO::getPoDate);
        SORT_WHITELIST.put("qty", FePartnerSettlementPoPO::getQty);
        SORT_WHITELIST.put("unitPrice", FePartnerSettlementPoPO::getUnitPrice);
    }

    private final FePartnerSettlementPoMapper mapper;

    @Override
    public PageResult<FePartnerSettlementPo> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                  String poNo, Long partnerId, String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerSettlementPoPO> wrapper = new LambdaQueryWrapper<FePartnerSettlementPoPO>()
            .eq(FePartnerSettlementPoPO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerSettlementPoPO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerSettlementPoPO::getDeptId, deptId)
            .like(poNo != null && !poNo.isBlank(), FePartnerSettlementPoPO::getPoNo, poNo)
            .eq(partnerId != null, FePartnerSettlementPoPO::getPartnerId, partnerId);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerSettlementPoPO::getId, FePartnerSettlementPoPO::getPoDate);
        IPage<FePartnerSettlementPoPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerSettlementPo> rows = page.getRecords().stream().map(FePartnerSettlementPoConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerSettlementPo selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerSettlementPoPO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerSettlementPoPO>()
            .eq(FePartnerSettlementPoPO::getId, id)
            .eq(FePartnerSettlementPoPO::getDelFlag, "0"));
        return FePartnerSettlementPoConverter.toDomain(po);
    }

    @Override
    public FePartnerSettlementPo selectByPoNo(String poNo) {
        if (poNo == null || poNo.isBlank()) {
            return null;
        }
        FePartnerSettlementPoPO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerSettlementPoPO>()
            .eq(FePartnerSettlementPoPO::getPoNo, poNo)
            .eq(FePartnerSettlementPoPO::getDelFlag, "0")
            .orderByDesc(FePartnerSettlementPoPO::getId)
            .last("LIMIT 1"));
        return FePartnerSettlementPoConverter.toDomain(po);
    }

    @Override
    public int countByPoNo(String poNo) {
        // poNo 为 null 时统计全部有效行（系统编号 genNo 用）；eq(col, null) 会生成 = NULL 恒不命中
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerSettlementPoPO>()
            .eq(poNo != null, FePartnerSettlementPoPO::getPoNo, poNo)
            .eq(FePartnerSettlementPoPO::getDelFlag, "0"));
        return count == null ? 0 : count.intValue();
    }

    @Override
    public Long insert(FePartnerSettlementPo po) {
        FePartnerSettlementPoPO persisted = FePartnerSettlementPoConverter.toPO(po);
        mapper.insert(persisted);
        return persisted.getId();
    }

    @Override
    public int update(FePartnerSettlementPo po) {
        return mapper.updateById(FePartnerSettlementPoConverter.toPO(po));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerSettlementPoPO>()
            .set(FePartnerSettlementPoPO::getDelFlag, "1")
            .in(FePartnerSettlementPoPO::getId, ids)
            .eq(FePartnerSettlementPoPO::getDelFlag, "0"));
    }
}
package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAsn;
import org.flowengine.partner.domain.repository.FePartnerAsnRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerAsnPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerAsnConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerAsnMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 到货通知单 ASN 仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerAsnRepositoryImpl implements FePartnerAsnRepository {

    private static final Map<String, SFunction<FePartnerAsnPO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("asnNo", FePartnerAsnPO::getAsnNo);
        SORT_WHITELIST.put("shipDate", FePartnerAsnPO::getShipDate);
        SORT_WHITELIST.put("eta", FePartnerAsnPO::getEta);
        SORT_WHITELIST.put("status", FePartnerAsnPO::getStatus);
    }

    private final FePartnerAsnMapper mapper;

    @Override
    public PageResult<FePartnerAsn> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                         String asnNo, Long poId, Long partnerId, String status,
                                         String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerAsnPO> wrapper = new LambdaQueryWrapper<FePartnerAsnPO>()
            .eq(FePartnerAsnPO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerAsnPO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerAsnPO::getDeptId, deptId)
            .like(asnNo != null && !asnNo.isBlank(), FePartnerAsnPO::getAsnNo, asnNo)
            .eq(poId != null, FePartnerAsnPO::getPoId, poId)
            .eq(partnerId != null, FePartnerAsnPO::getPartnerId, partnerId)
            .eq(status != null && !status.isBlank(), FePartnerAsnPO::getStatus, status);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerAsnPO::getId, FePartnerAsnPO::getShipDate);
        IPage<FePartnerAsnPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerAsn> rows = page.getRecords().stream().map(FePartnerAsnConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FePartnerAsn> selectByPoId(Long poId) {
        if (poId == null) {
            return List.of();
        }
        return mapper.selectList(new LambdaQueryWrapper<FePartnerAsnPO>()
                .eq(FePartnerAsnPO::getPoId, poId)
                .eq(FePartnerAsnPO::getDelFlag, "0")
                .orderByDesc(FePartnerAsnPO::getShipDate)
                .orderByDesc(FePartnerAsnPO::getId))
            .stream().map(FePartnerAsnConverter::toDomain).toList();
    }

    @Override
    public FePartnerAsn selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerAsnPO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerAsnPO>()
            .eq(FePartnerAsnPO::getId, id)
            .eq(FePartnerAsnPO::getDelFlag, "0"));
        return FePartnerAsnConverter.toDomain(po);
    }

    @Override
    public int countByAsnNo(String asnNo) {
        // asnNo 为 null 时统计全部有效行（系统编号 genNo 用）；eq(col, null) 会生成 = NULL 恒不命中
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerAsnPO>()
            .eq(asnNo != null, FePartnerAsnPO::getAsnNo, asnNo)
            .eq(FePartnerAsnPO::getDelFlag, "0"));
        return count == null ? 0 : count.intValue();
    }

    @Override
    public Long insert(FePartnerAsn asn) {
        FePartnerAsnPO po = FePartnerAsnConverter.toPO(asn);
        mapper.insert(po);
        return po.getId();
    }

    @Override
    public int update(FePartnerAsn asn) {
        return mapper.updateById(FePartnerAsnConverter.toPO(asn));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerAsnPO>()
            .set(FePartnerAsnPO::getDelFlag, "1")
            .in(FePartnerAsnPO::getId, ids)
            .eq(FePartnerAsnPO::getDelFlag, "0"));
    }

    @Override
    public int deleteByPoId(Long poId) {
        if (poId == null) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerAsnPO>()
            .set(FePartnerAsnPO::getDelFlag, "1")
            .eq(FePartnerAsnPO::getPoId, poId)
            .eq(FePartnerAsnPO::getDelFlag, "0"));
    }
}

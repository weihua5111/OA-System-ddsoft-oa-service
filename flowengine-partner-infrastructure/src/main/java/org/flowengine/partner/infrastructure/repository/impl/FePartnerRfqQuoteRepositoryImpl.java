package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRfqQuote;
import org.flowengine.partner.domain.repository.FePartnerRfqQuoteRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerRfqQuotePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerRfqQuoteConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerRfqQuoteMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 询价报价仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerRfqQuoteRepositoryImpl implements FePartnerRfqQuoteRepository {

    private static final Map<String, SFunction<FePartnerRfqQuotePO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("quotedAt", FePartnerRfqQuotePO::getQuotedAt);
        SORT_WHITELIST.put("score", FePartnerRfqQuotePO::getScore);
        SORT_WHITELIST.put("leadDays", FePartnerRfqQuotePO::getLeadDays);
        SORT_WHITELIST.put("taxRate", FePartnerRfqQuotePO::getTaxRate);
        SORT_WHITELIST.put("status", FePartnerRfqQuotePO::getStatus);
    }

    private final FePartnerRfqQuoteMapper mapper;

    @Override
    public PageResult<FePartnerRfqQuote> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                              Long rfqId, Long partnerId, String status,
                                              String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerRfqQuotePO> wrapper = new LambdaQueryWrapper<FePartnerRfqQuotePO>()
            .eq(FePartnerRfqQuotePO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerRfqQuotePO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerRfqQuotePO::getDeptId, deptId)
            .eq(rfqId != null, FePartnerRfqQuotePO::getRfqId, rfqId)
            .eq(partnerId != null, FePartnerRfqQuotePO::getPartnerId, partnerId)
            .eq(status != null && !status.isBlank(), FePartnerRfqQuotePO::getStatus, status);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerRfqQuotePO::getId, FePartnerRfqQuotePO::getQuotedAt);
        IPage<FePartnerRfqQuotePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerRfqQuote> rows = page.getRecords().stream().map(FePartnerRfqQuoteConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FePartnerRfqQuote> selectByRfqId(Long rfqId) {
        if (rfqId == null) {
            return List.of();
        }
        return mapper.selectList(new LambdaQueryWrapper<FePartnerRfqQuotePO>()
                .eq(FePartnerRfqQuotePO::getRfqId, rfqId)
                .eq(FePartnerRfqQuotePO::getDelFlag, "0")
                .orderByDesc(FePartnerRfqQuotePO::getQuotedAt)
                .orderByDesc(FePartnerRfqQuotePO::getId))
            .stream().map(FePartnerRfqQuoteConverter::toDomain).toList();
    }

    @Override
    public FePartnerRfqQuote selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerRfqQuotePO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerRfqQuotePO>()
            .eq(FePartnerRfqQuotePO::getId, id)
            .eq(FePartnerRfqQuotePO::getDelFlag, "0"));
        return FePartnerRfqQuoteConverter.toDomain(po);
    }

    @Override
    public FePartnerRfqQuote selectActiveByRfqAndPartner(Long rfqId, Long partnerId) {
        if (rfqId == null || partnerId == null) {
            return null;
        }
        FePartnerRfqQuotePO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerRfqQuotePO>()
            .eq(FePartnerRfqQuotePO::getRfqId, rfqId)
            .eq(FePartnerRfqQuotePO::getPartnerId, partnerId)
            .ne(FePartnerRfqQuotePO::getStatus, "rejected")
            .eq(FePartnerRfqQuotePO::getDelFlag, "0")
            .orderByDesc(FePartnerRfqQuotePO::getId)
            .last("LIMIT 1"));
        return FePartnerRfqQuoteConverter.toDomain(po);
    }

    @Override
    public Long insert(FePartnerRfqQuote quote) {
        FePartnerRfqQuotePO po = FePartnerRfqQuoteConverter.toPO(quote);
        mapper.insert(po);
        return po.getId();
    }

    @Override
    public int update(FePartnerRfqQuote quote) {
        return mapper.updateById(FePartnerRfqQuoteConverter.toPO(quote));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerRfqQuotePO>()
            .set(FePartnerRfqQuotePO::getDelFlag, "1")
            .in(FePartnerRfqQuotePO::getId, ids)
            .eq(FePartnerRfqQuotePO::getDelFlag, "0"));
    }

    @Override
    public int deleteByRfqId(Long rfqId) {
        if (rfqId == null) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerRfqQuotePO>()
            .set(FePartnerRfqQuotePO::getDelFlag, "1")
            .eq(FePartnerRfqQuotePO::getRfqId, rfqId)
            .eq(FePartnerRfqQuotePO::getDelFlag, "0"));
    }
}
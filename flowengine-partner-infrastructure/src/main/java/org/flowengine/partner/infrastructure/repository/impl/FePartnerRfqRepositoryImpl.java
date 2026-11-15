package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRfq;
import org.flowengine.partner.domain.repository.FePartnerRfqRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerRfqPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerRfqConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerRfqMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 询价单仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerRfqRepositoryImpl implements FePartnerRfqRepository {

    private static final Map<String, SFunction<FePartnerRfqPO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("rfqNo", FePartnerRfqPO::getRfqNo);
        SORT_WHITELIST.put("title", FePartnerRfqPO::getTitle);
        SORT_WHITELIST.put("status", FePartnerRfqPO::getStatus);
        SORT_WHITELIST.put("deadline", FePartnerRfqPO::getDeadline);
        SORT_WHITELIST.put("estAmount", FePartnerRfqPO::getEstAmount);
        SORT_WHITELIST.put("createdAt", FePartnerRfqPO::getCreatedAt);
    }

    private final FePartnerRfqMapper mapper;

    @Override
    public PageResult<FePartnerRfq> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                         String title, String rfqNo, String status, String category,
                                         String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerRfqPO> wrapper = new LambdaQueryWrapper<FePartnerRfqPO>()
            .eq(FePartnerRfqPO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerRfqPO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerRfqPO::getDeptId, deptId)
            .like(title != null && !title.isBlank(), FePartnerRfqPO::getTitle, title)
            .like(rfqNo != null && !rfqNo.isBlank(), FePartnerRfqPO::getRfqNo, rfqNo)
            .eq(status != null && !status.isBlank(), FePartnerRfqPO::getStatus, status)
            .eq(category != null && !category.isBlank(), FePartnerRfqPO::getCategory, category);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerRfqPO::getId, FePartnerRfqPO::getCreatedAt);
        IPage<FePartnerRfqPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerRfq> rows = page.getRecords().stream().map(FePartnerRfqConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerRfq selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerRfqPO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerRfqPO>()
            .eq(FePartnerRfqPO::getId, id)
            .eq(FePartnerRfqPO::getDelFlag, "0"));
        return FePartnerRfqConverter.toDomain(po);
    }

    @Override
    public int countByRfqNo(String rfqNo) {
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerRfqPO>()
            .eq(FePartnerRfqPO::getRfqNo, rfqNo)
            .eq(FePartnerRfqPO::getDelFlag, "0"));
        return count == null ? 0 : count.intValue();
    }

    @Override
    public Long insert(FePartnerRfq rfq) {
        FePartnerRfqPO po = FePartnerRfqConverter.toPO(rfq);
        mapper.insert(po);
        return po.getId();
    }

    @Override
    public int update(FePartnerRfq rfq) {
        return mapper.updateById(FePartnerRfqConverter.toPO(rfq));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerRfqPO>()
            .set(FePartnerRfqPO::getDelFlag, "1")
            .in(FePartnerRfqPO::getId, ids)
            .eq(FePartnerRfqPO::getDelFlag, "0"));
    }
}
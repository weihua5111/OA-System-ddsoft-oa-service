package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAward;
import org.flowengine.partner.domain.repository.FePartnerAwardRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerAwardPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerAwardConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerAwardMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 授标份额仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerAwardRepositoryImpl implements FePartnerAwardRepository {

    private static final Map<String, SFunction<FePartnerAwardPO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("share", FePartnerAwardPO::getShare);
        SORT_WHITELIST.put("amount", FePartnerAwardPO::getAmount);
        SORT_WHITELIST.put("awardedAt", FePartnerAwardPO::getAwardedAt);
    }

    private final FePartnerAwardMapper mapper;

    @Override
    public PageResult<FePartnerAward> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                           Long rfqId, Long partnerId, String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerAwardPO> wrapper = new LambdaQueryWrapper<FePartnerAwardPO>()
            .eq(FePartnerAwardPO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerAwardPO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerAwardPO::getDeptId, deptId)
            .eq(rfqId != null, FePartnerAwardPO::getRfqId, rfqId)
            .eq(partnerId != null, FePartnerAwardPO::getPartnerId, partnerId);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerAwardPO::getId, FePartnerAwardPO::getAwardedAt);
        IPage<FePartnerAwardPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerAward> rows = page.getRecords().stream().map(FePartnerAwardConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FePartnerAward> selectByRfqId(Long rfqId) {
        if (rfqId == null) {
            return List.of();
        }
        return mapper.selectList(new LambdaQueryWrapper<FePartnerAwardPO>()
                .eq(FePartnerAwardPO::getRfqId, rfqId)
                .eq(FePartnerAwardPO::getDelFlag, "0")
                .orderByDesc(FePartnerAwardPO::getShare)
                .orderByDesc(FePartnerAwardPO::getId))
            .stream().map(FePartnerAwardConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerAward award) {
        FePartnerAwardPO po = FePartnerAwardConverter.toPO(award);
        mapper.insert(po);
        return po.getId();
    }

    @Override
    public int deleteByRfqId(Long rfqId) {
        if (rfqId == null) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerAwardPO>()
            .set(FePartnerAwardPO::getDelFlag, "1")
            .eq(FePartnerAwardPO::getRfqId, rfqId)
            .eq(FePartnerAwardPO::getDelFlag, "0"));
    }
}
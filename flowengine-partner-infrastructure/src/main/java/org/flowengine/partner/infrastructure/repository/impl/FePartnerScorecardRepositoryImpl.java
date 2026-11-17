package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerScorecard;
import org.flowengine.partner.domain.repository.FePartnerScorecardRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerScorecardPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerScorecardConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerScorecardMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 绩效记分卡仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：契约 list 无筛选参数，selectPage 不带 query；
 * 无归属列，不做 owner 收敛（评估流转跨部门，§5.13）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerScorecardRepositoryImpl implements FePartnerScorecardRepository {

    private final FePartnerScorecardMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerScorecardPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("period", FePartnerScorecardPO::getPeriod),
            Map.entry("status", FePartnerScorecardPO::getStatus),
            Map.entry("scoredAt", FePartnerScorecardPO::getScoredAt),
            Map.entry("publishedAt", FePartnerScorecardPO::getPublishedAt),
            Map.entry("createTime", FePartnerScorecardPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerScorecard> selectPage(int pageNum, int pageSize) {
        LambdaQueryWrapper<FePartnerScorecardPO> wrapper = new LambdaQueryWrapper<FePartnerScorecardPO>()
                .eq(FePartnerScorecardPO::getDelFlag, NOT_DELETED);
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerScorecardPO::getId, FePartnerScorecardPO::getCreateTime);
        Page<FePartnerScorecardPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerScorecardConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerScorecard selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerScorecardPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerScorecardPO::getId, id)
                .eq(FePartnerScorecardPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerScorecardConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerScorecard entity) {
        FePartnerScorecardPO po = FePartnerScorecardConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerScorecard entity) {
        return mapper.updateById(FePartnerScorecardConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerScorecardPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerScorecardPO::getId, ids)
                .eq(FePartnerScorecardPO::getDelFlag, NOT_DELETED)
                .set(FePartnerScorecardPO::getDelFlag, DELETED)
                .set(FePartnerScorecardPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}

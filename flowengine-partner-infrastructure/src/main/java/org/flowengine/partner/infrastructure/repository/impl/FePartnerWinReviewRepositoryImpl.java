package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerWinReview;
import org.flowengine.partner.domain.repository.FePartnerWinReviewRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerWinReviewPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerWinReviewConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerWinReviewMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 赢单/丢单复盘仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：一个商机一条，selectByOppId 供补录守卫；契约未定义 list 端点。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerWinReviewRepositoryImpl implements FePartnerWinReviewRepository {

    private final FePartnerWinReviewMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerWinReviewPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("result", FePartnerWinReviewPO::getResult),
            Map.entry("amount", FePartnerWinReviewPO::getAmount),
            Map.entry("createdAt", FePartnerWinReviewPO::getCreatedAt),
            Map.entry("createTime", FePartnerWinReviewPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerWinReview> selectPage(int pageNum, int pageSize) {
        LambdaQueryWrapper<FePartnerWinReviewPO> wrapper = new LambdaQueryWrapper<FePartnerWinReviewPO>()
                .eq(FePartnerWinReviewPO::getDelFlag, NOT_DELETED);
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerWinReviewPO::getId, FePartnerWinReviewPO::getCreateTime);
        Page<FePartnerWinReviewPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerWinReviewConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerWinReview selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerWinReviewPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerWinReviewPO::getId, id)
                .eq(FePartnerWinReviewPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerWinReviewConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FePartnerWinReview selectByOppId(Long oppId) {
        if (oppId == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerWinReviewPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerWinReviewPO::getOppId, oppId)
                .eq(FePartnerWinReviewPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerWinReviewConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerWinReview entity) {
        FePartnerWinReviewPO po = FePartnerWinReviewConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerWinReview entity) {
        return mapper.updateById(FePartnerWinReviewConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerWinReviewPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerWinReviewPO::getId, ids)
                .eq(FePartnerWinReviewPO::getDelFlag, NOT_DELETED)
                .set(FePartnerWinReviewPO::getDelFlag, DELETED)
                .set(FePartnerWinReviewPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
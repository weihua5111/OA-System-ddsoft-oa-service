package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerReviewPlan;
import org.flowengine.partner.domain.query.FePartnerReviewPlanQuery;
import org.flowengine.partner.domain.repository.FePartnerReviewPlanRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerReviewPlanPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerReviewPlanConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerReviewPlanMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 伙伴复审计划仓储实现。
 * 20261116-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）。
 * 列表收敛 partner_id IN (可访问伙伴集合)：scopePartnerIds 为 null 时不收敛（超管 all）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerReviewPlanRepositoryImpl implements FePartnerReviewPlanRepository {

    private final FePartnerReviewPlanMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerReviewPlanPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("nextReviewDate", FePartnerReviewPlanPO::getNextReviewDate),
            Map.entry("lastReviewDate", FePartnerReviewPlanPO::getLastReviewDate),
            Map.entry("createTime", FePartnerReviewPlanPO::getCreateTime)
    );

    @Override
    public FePartnerReviewPlan selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerReviewPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerReviewPlanPO::getId, id)
                .eq(FePartnerReviewPlanPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerReviewPlanConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerReviewPlan> selectPage(int pageNum, int pageSize, FePartnerReviewPlanQuery query,
                                                      List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerReviewPlanPO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerReviewPlanPO::getId, FePartnerReviewPlanPO::getCreateTime);
        Page<FePartnerReviewPlanPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerReviewPlanConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerReviewPlan entity) {
        FePartnerReviewPlanPO po = FePartnerReviewPlanConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerReviewPlan entity) {
        return mapper.updateById(FePartnerReviewPlanConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerReviewPlanPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerReviewPlanPO::getId, ids)
                .eq(FePartnerReviewPlanPO::getDelFlag, NOT_DELETED)
                .set(FePartnerReviewPlanPO::getDelFlag, DELETED)
                .set(FePartnerReviewPlanPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<FePartnerReviewPlan> selectByPartnerId(Long partnerId) {
        if (partnerId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerReviewPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerReviewPlanPO::getPartnerId, partnerId)
                .eq(FePartnerReviewPlanPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerReviewPlanPO::getCreateTime)
                .orderByAsc(FePartnerReviewPlanPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerReviewPlanConverter::toDomain).toList();
    }

    @Override
    public List<FePartnerReviewPlan> selectByPartnerIds(List<Long> partnerIds) {
        if (partnerIds != null && partnerIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerReviewPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerReviewPlanPO::getDelFlag, NOT_DELETED)
                .in(partnerIds != null, FePartnerReviewPlanPO::getPartnerId, partnerIds)
                .orderByAsc(FePartnerReviewPlanPO::getCreateTime)
                .orderByAsc(FePartnerReviewPlanPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerReviewPlanConverter::toDomain).toList();
    }

    private LambdaQueryWrapper<FePartnerReviewPlanPO> buildWrapper(FePartnerReviewPlanQuery query,
                                                                   List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerReviewPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerReviewPlanPO::getDelFlag, NOT_DELETED);
        wrapper.in(scopePartnerIds != null, FePartnerReviewPlanPO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerReviewPlanPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getReviewType()), FePartnerReviewPlanPO::getReviewType, query.getReviewType())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerReviewPlanPO::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerReviewPlanPO::getReviewer, query.getKeyword()));
        return wrapper;
    }
}

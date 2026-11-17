package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSuccessorPlan;
import org.flowengine.partner.domain.query.FePartnerSuccessorPlanQuery;
import org.flowengine.partner.domain.repository.FePartnerSuccessorPlanRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerSuccessorPlanPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerSuccessorPlanConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerSuccessorPlanMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 承接方案仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：读面补充按 exitId/partnerId/successorId/status/category 过滤（exit 无 owner 列，不做三档收敛）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerSuccessorPlanRepositoryImpl implements FePartnerSuccessorPlanRepository {

    private final FePartnerSuccessorPlanMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerSuccessorPlanPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("share", FePartnerSuccessorPlanPO::getShare),
            Map.entry("status", FePartnerSuccessorPlanPO::getStatus),
            Map.entry("category", FePartnerSuccessorPlanPO::getCategory),
            Map.entry("createdAt", FePartnerSuccessorPlanPO::getCreatedAt),
            Map.entry("confirmedAt", FePartnerSuccessorPlanPO::getConfirmedAt),
            Map.entry("createTime", FePartnerSuccessorPlanPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerSuccessorPlan> selectPage(int pageNum, int pageSize, FePartnerSuccessorPlanQuery query) {
        LambdaQueryWrapper<FePartnerSuccessorPlanPO> wrapper = new LambdaQueryWrapper<FePartnerSuccessorPlanPO>()
                .eq(FePartnerSuccessorPlanPO::getDelFlag, NOT_DELETED)
                .eq(query.getExitId() != null, FePartnerSuccessorPlanPO::getExitId, query.getExitId())
                .eq(query.getPartnerId() != null, FePartnerSuccessorPlanPO::getPartnerId, query.getPartnerId())
                .eq(query.getSuccessorId() != null, FePartnerSuccessorPlanPO::getSuccessorId, query.getSuccessorId())
                .eq(query.getStatus() != null && !query.getStatus().isBlank(), FePartnerSuccessorPlanPO::getStatus, query.getStatus())
                .eq(query.getCategory() != null && !query.getCategory().isBlank(), FePartnerSuccessorPlanPO::getCategory, query.getCategory());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerSuccessorPlanPO::getId, FePartnerSuccessorPlanPO::getCreateTime);
        Page<FePartnerSuccessorPlanPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerSuccessorPlanConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerSuccessorPlan selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerSuccessorPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerSuccessorPlanPO::getId, id)
                .eq(FePartnerSuccessorPlanPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerSuccessorPlanConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerSuccessorPlan> selectByExitId(Long exitId) {
        if (exitId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerSuccessorPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerSuccessorPlanPO::getExitId, exitId)
                .eq(FePartnerSuccessorPlanPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerSuccessorPlanPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerSuccessorPlanConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerSuccessorPlan entity) {
        FePartnerSuccessorPlanPO po = FePartnerSuccessorPlanConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerSuccessorPlan entity) {
        return mapper.updateById(FePartnerSuccessorPlanConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerSuccessorPlanPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerSuccessorPlanPO::getId, ids)
                .eq(FePartnerSuccessorPlanPO::getDelFlag, NOT_DELETED)
                .set(FePartnerSuccessorPlanPO::getDelFlag, DELETED)
                .set(FePartnerSuccessorPlanPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
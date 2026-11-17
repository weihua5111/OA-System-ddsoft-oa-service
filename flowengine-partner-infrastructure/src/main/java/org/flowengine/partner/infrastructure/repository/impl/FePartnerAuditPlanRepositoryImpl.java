package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAuditPlan;
import org.flowengine.partner.domain.query.FePartnerAuditPlanQuery;
import org.flowengine.partner.domain.repository.FePartnerAuditPlanRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerAuditPlanPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerAuditPlanConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerAuditPlanMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 审核计划仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：读面补充按 partnerId/status/type/keyword 过滤（audit 无 owner 列，不做三档收敛）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerAuditPlanRepositoryImpl implements FePartnerAuditPlanRepository {

    private final FePartnerAuditPlanMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerAuditPlanPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("auditNo", FePartnerAuditPlanPO::getAuditNo),
            Map.entry("plannedDate", FePartnerAuditPlanPO::getPlannedDate),
            Map.entry("actualDate", FePartnerAuditPlanPO::getActualDate),
            Map.entry("status", FePartnerAuditPlanPO::getStatus),
            Map.entry("score", FePartnerAuditPlanPO::getScore),
            Map.entry("createTime", FePartnerAuditPlanPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerAuditPlan> selectPage(int pageNum, int pageSize, FePartnerAuditPlanQuery query) {
        boolean hasKeyword = query.getKeyword() != null && !query.getKeyword().isBlank();
        String keyword = hasKeyword ? query.getKeyword().trim() : null;
        LambdaQueryWrapper<FePartnerAuditPlanPO> wrapper = new LambdaQueryWrapper<FePartnerAuditPlanPO>()
                .eq(FePartnerAuditPlanPO::getDelFlag, NOT_DELETED)
                .eq(query.getPartnerId() != null, FePartnerAuditPlanPO::getPartnerId, query.getPartnerId())
                .eq(query.getStatus() != null && !query.getStatus().isBlank(), FePartnerAuditPlanPO::getStatus, query.getStatus())
                .eq(query.getType() != null && !query.getType().isBlank(), FePartnerAuditPlanPO::getType, query.getType())
                .and(hasKeyword, w -> w.like(FePartnerAuditPlanPO::getAuditNo, keyword)
                        .or().like(FePartnerAuditPlanPO::getScope, keyword));
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerAuditPlanPO::getId, FePartnerAuditPlanPO::getCreateTime);
        Page<FePartnerAuditPlanPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerAuditPlanConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerAuditPlan selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerAuditPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerAuditPlanPO::getId, id)
                .eq(FePartnerAuditPlanPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerAuditPlanConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerAuditPlan entity) {
        FePartnerAuditPlanPO po = FePartnerAuditPlanConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerAuditPlan entity) {
        return mapper.updateById(FePartnerAuditPlanConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerAuditPlanPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerAuditPlanPO::getId, ids)
                .eq(FePartnerAuditPlanPO::getDelFlag, NOT_DELETED)
                .set(FePartnerAuditPlanPO::getDelFlag, DELETED)
                .set(FePartnerAuditPlanPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerJointOpportunity;
import org.flowengine.partner.domain.query.FePartnerJointOpportunityQuery;
import org.flowengine.partner.domain.repository.FePartnerJointOpportunityRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerJointOpportunityPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerJointOpportunityConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerJointOpportunityMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 联合商机快照仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerJointOpportunityRepositoryImpl implements FePartnerJointOpportunityRepository {

    private final FePartnerJointOpportunityMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerJointOpportunityPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("partner", FePartnerJointOpportunityPO::getPartner),
            Map.entry("name", FePartnerJointOpportunityPO::getName),
            Map.entry("stage", FePartnerJointOpportunityPO::getStage),
            Map.entry("amount", FePartnerJointOpportunityPO::getAmount),
            Map.entry("owner", FePartnerJointOpportunityPO::getOwner),
            Map.entry("crmOpp", FePartnerJointOpportunityPO::getCrmOpp),
            Map.entry("createTime", FePartnerJointOpportunityPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerJointOpportunity> selectPage(int pageNum, int pageSize, FePartnerJointOpportunityQuery query) {
        LambdaQueryWrapper<FePartnerJointOpportunityPO> wrapper = new LambdaQueryWrapper<FePartnerJointOpportunityPO>()
                .eq(FePartnerJointOpportunityPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerJointOpportunityPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerJointOpportunityPO::getDeptId, query.getDeptId())
                .eq(StringUtils.isNotBlank(query.getStage()), FePartnerJointOpportunityPO::getStage, query.getStage())
                .like(StringUtils.isNotBlank(query.getKeyword()), FePartnerJointOpportunityPO::getName, query.getKeyword());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerJointOpportunityPO::getId, FePartnerJointOpportunityPO::getCreateTime);
        Page<FePartnerJointOpportunityPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerJointOpportunityConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerJointOpportunity selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerJointOpportunityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerJointOpportunityPO::getId, id)
                .eq(FePartnerJointOpportunityPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerJointOpportunityConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerJointOpportunity entity) {
        FePartnerJointOpportunityPO po = FePartnerJointOpportunityConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerJointOpportunity entity) {
        return mapper.updateById(FePartnerJointOpportunityConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerJointOpportunityPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerJointOpportunityPO::getId, ids)
                .eq(FePartnerJointOpportunityPO::getDelFlag, NOT_DELETED)
                .set(FePartnerJointOpportunityPO::getDelFlag, DELETED)
                .set(FePartnerJointOpportunityPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
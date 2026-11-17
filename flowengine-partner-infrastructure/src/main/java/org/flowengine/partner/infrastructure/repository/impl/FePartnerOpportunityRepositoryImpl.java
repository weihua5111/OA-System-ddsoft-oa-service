package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerOpportunity;
import org.flowengine.partner.domain.query.FePartnerOpportunityQuery;
import org.flowengine.partner.domain.repository.FePartnerOpportunityRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerOpportunityPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerOpportunityConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerOpportunityMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 专项商机仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：keyword 对 title/oppNo/customerName 三列 OR 模糊；
 * owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerOpportunityRepositoryImpl implements FePartnerOpportunityRepository {

    private final FePartnerOpportunityMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerOpportunityPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("oppNo", FePartnerOpportunityPO::getOppNo),
            Map.entry("title", FePartnerOpportunityPO::getTitle),
            Map.entry("customerName", FePartnerOpportunityPO::getCustomerName),
            Map.entry("expectedAmount", FePartnerOpportunityPO::getExpectedAmount),
            Map.entry("stage", FePartnerOpportunityPO::getStage),
            Map.entry("source", FePartnerOpportunityPO::getSource),
            Map.entry("owner", FePartnerOpportunityPO::getOwner),
            Map.entry("createdAt", FePartnerOpportunityPO::getCreatedAt),
            Map.entry("createTime", FePartnerOpportunityPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerOpportunity> selectPage(int pageNum, int pageSize, FePartnerOpportunityQuery query) {
        String keyword = query.getKeyword();
        LambdaQueryWrapper<FePartnerOpportunityPO> wrapper = new LambdaQueryWrapper<FePartnerOpportunityPO>()
                .eq(FePartnerOpportunityPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerOpportunityPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerOpportunityPO::getDeptId, query.getDeptId())
                .eq(StringUtils.isNotBlank(query.getStage()), FePartnerOpportunityPO::getStage, query.getStage())
                .eq(query.getPartnerId() != null, FePartnerOpportunityPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getSource()), FePartnerOpportunityPO::getSource, query.getSource())
                .and(StringUtils.isNotBlank(keyword), w -> w
                        .like(FePartnerOpportunityPO::getTitle, keyword)
                        .or().like(FePartnerOpportunityPO::getOppNo, keyword)
                        .or().like(FePartnerOpportunityPO::getCustomerName, keyword));
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerOpportunityPO::getId, FePartnerOpportunityPO::getCreateTime);
        Page<FePartnerOpportunityPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerOpportunityConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerOpportunity selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerOpportunityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerOpportunityPO::getId, id)
                .eq(FePartnerOpportunityPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerOpportunityConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerOpportunity entity) {
        FePartnerOpportunityPO po = FePartnerOpportunityConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerOpportunity entity) {
        return mapper.updateById(FePartnerOpportunityConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerOpportunityPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerOpportunityPO::getId, ids)
                .eq(FePartnerOpportunityPO::getDelFlag, NOT_DELETED)
                .set(FePartnerOpportunityPO::getDelFlag, DELETED)
                .set(FePartnerOpportunityPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
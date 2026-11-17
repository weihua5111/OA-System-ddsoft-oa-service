package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMarketingCampaign;
import org.flowengine.partner.domain.query.FePartnerMarketingCampaignQuery;
import org.flowengine.partner.domain.repository.FePartnerMarketingCampaignRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerMarketingCampaignPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerMarketingCampaignConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerMarketingCampaignMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 联合营销活动仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerMarketingCampaignRepositoryImpl implements FePartnerMarketingCampaignRepository {

    private final FePartnerMarketingCampaignMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerMarketingCampaignPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("name", FePartnerMarketingCampaignPO::getName),
            Map.entry("partnerId", FePartnerMarketingCampaignPO::getPartnerId),
            Map.entry("type", FePartnerMarketingCampaignPO::getType),
            Map.entry("budget", FePartnerMarketingCampaignPO::getBudget),
            Map.entry("usedAmount", FePartnerMarketingCampaignPO::getUsedAmount),
            Map.entry("status", FePartnerMarketingCampaignPO::getStatus),
            Map.entry("startDate", FePartnerMarketingCampaignPO::getStartDate),
            Map.entry("endDate", FePartnerMarketingCampaignPO::getEndDate),
            Map.entry("createTime", FePartnerMarketingCampaignPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerMarketingCampaign> selectPage(int pageNum, int pageSize, FePartnerMarketingCampaignQuery query) {
        LambdaQueryWrapper<FePartnerMarketingCampaignPO> wrapper = new LambdaQueryWrapper<FePartnerMarketingCampaignPO>()
                .eq(FePartnerMarketingCampaignPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerMarketingCampaignPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerMarketingCampaignPO::getDeptId, query.getDeptId())
                .eq(query.getPartnerId() != null, FePartnerMarketingCampaignPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getType()), FePartnerMarketingCampaignPO::getType, query.getType())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerMarketingCampaignPO::getStatus, query.getStatus())
                .like(StringUtils.isNotBlank(query.getKeyword()), FePartnerMarketingCampaignPO::getName, query.getKeyword());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerMarketingCampaignPO::getId, FePartnerMarketingCampaignPO::getCreateTime);
        Page<FePartnerMarketingCampaignPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerMarketingCampaignConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerMarketingCampaign selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerMarketingCampaignPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerMarketingCampaignPO::getId, id)
                .eq(FePartnerMarketingCampaignPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerMarketingCampaignConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerMarketingCampaign entity) {
        FePartnerMarketingCampaignPO po = FePartnerMarketingCampaignConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerMarketingCampaign entity) {
        return mapper.updateById(FePartnerMarketingCampaignConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerMarketingCampaignPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerMarketingCampaignPO::getId, ids)
                .eq(FePartnerMarketingCampaignPO::getDelFlag, NOT_DELETED)
                .set(FePartnerMarketingCampaignPO::getDelFlag, DELETED)
                .set(FePartnerMarketingCampaignPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}

package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerOffPortalDeal;
import org.flowengine.partner.domain.query.FePartnerOffPortalDealQuery;
import org.flowengine.partner.domain.repository.FePartnerOffPortalDealRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerOffPortalDealPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerOffPortalDealConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerOffPortalDealMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 体外报备仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：列表 owner 收敛；受理守卫查询为公司全量（归因分桶不可按归属裁剪）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerOffPortalDealRepositoryImpl implements FePartnerOffPortalDealRepository {

    private final FePartnerOffPortalDealMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    private static final String STATUS_ACCEPTED = "accepted";

    private static final Map<String, SFunction<FePartnerOffPortalDealPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("partnerName", FePartnerOffPortalDealPO::getPartnerName),
            Map.entry("partnerId", FePartnerOffPortalDealPO::getPartnerId),
            Map.entry("customer", FePartnerOffPortalDealPO::getCustomer),
            Map.entry("opportunityId", FePartnerOffPortalDealPO::getOpportunityId),
            Map.entry("amount", FePartnerOffPortalDealPO::getAmount),
            Map.entry("status", FePartnerOffPortalDealPO::getStatus),
            Map.entry("submittedAt", FePartnerOffPortalDealPO::getSubmittedAt),
            Map.entry("createTime", FePartnerOffPortalDealPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerOffPortalDeal> selectPage(int pageNum, int pageSize, FePartnerOffPortalDealQuery query) {
        LambdaQueryWrapper<FePartnerOffPortalDealPO> wrapper = new LambdaQueryWrapper<FePartnerOffPortalDealPO>()
                .eq(FePartnerOffPortalDealPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerOffPortalDealPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerOffPortalDealPO::getDeptId, query.getDeptId())
                .eq(query.getPartnerId() != null, FePartnerOffPortalDealPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerOffPortalDealPO::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerOffPortalDealPO::getCustomer, query.getKeyword())
                        .or().like(FePartnerOffPortalDealPO::getOpportunityId, query.getKeyword())
                        .or().like(FePartnerOffPortalDealPO::getPartnerName, query.getKeyword()));
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerOffPortalDealPO::getId, FePartnerOffPortalDealPO::getCreateTime);
        Page<FePartnerOffPortalDealPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerOffPortalDealConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerOffPortalDeal selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerOffPortalDealPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerOffPortalDealPO::getId, id)
                .eq(FePartnerOffPortalDealPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerOffPortalDealConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerOffPortalDeal> selectByOpportunityId(String opportunityId) {
        LambdaQueryWrapper<FePartnerOffPortalDealPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerOffPortalDealPO::getDelFlag, NOT_DELETED)
                .eq(FePartnerOffPortalDealPO::getOpportunityId, opportunityId)
                .orderByAsc(FePartnerOffPortalDealPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerOffPortalDealConverter::toDomain).toList();
    }

    @Override
    public List<FePartnerOffPortalDeal> selectAcceptedByPartnerAndCustomer(Long partnerId, String customer) {
        LambdaQueryWrapper<FePartnerOffPortalDealPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerOffPortalDealPO::getDelFlag, NOT_DELETED)
                .eq(FePartnerOffPortalDealPO::getPartnerId, partnerId)
                .eq(FePartnerOffPortalDealPO::getCustomer, customer)
                .eq(FePartnerOffPortalDealPO::getStatus, STATUS_ACCEPTED)
                .orderByAsc(FePartnerOffPortalDealPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerOffPortalDealConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerOffPortalDeal entity) {
        FePartnerOffPortalDealPO po = FePartnerOffPortalDealConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerOffPortalDeal entity) {
        return mapper.updateById(FePartnerOffPortalDealConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerOffPortalDealPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerOffPortalDealPO::getId, ids)
                .eq(FePartnerOffPortalDealPO::getDelFlag, NOT_DELETED)
                .set(FePartnerOffPortalDealPO::getDelFlag, DELETED)
                .set(FePartnerOffPortalDealPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}

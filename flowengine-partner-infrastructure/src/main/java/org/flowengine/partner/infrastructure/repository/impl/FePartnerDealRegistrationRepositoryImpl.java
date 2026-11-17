package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerDealRegistration;
import org.flowengine.partner.domain.query.FePartnerDealRegistrationQuery;
import org.flowengine.partner.domain.repository.FePartnerDealRegistrationRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerDealRegistrationPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerDealRegistrationConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerDealRegistrationMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 商机报备快照仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerDealRegistrationRepositoryImpl implements FePartnerDealRegistrationRepository {

    private final FePartnerDealRegistrationMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerDealRegistrationPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("partner", FePartnerDealRegistrationPO::getPartner),
            Map.entry("customer", FePartnerDealRegistrationPO::getCustomer),
            Map.entry("project", FePartnerDealRegistrationPO::getProject),
            Map.entry("amount", FePartnerDealRegistrationPO::getAmount),
            Map.entry("expectedDate", FePartnerDealRegistrationPO::getExpectedDate),
            Map.entry("protectUntil", FePartnerDealRegistrationPO::getProtectUntil),
            Map.entry("status", FePartnerDealRegistrationPO::getStatus),
            Map.entry("createTime", FePartnerDealRegistrationPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerDealRegistration> selectPage(int pageNum, int pageSize, FePartnerDealRegistrationQuery query) {
        LambdaQueryWrapper<FePartnerDealRegistrationPO> wrapper = new LambdaQueryWrapper<FePartnerDealRegistrationPO>()
                .eq(FePartnerDealRegistrationPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerDealRegistrationPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerDealRegistrationPO::getDeptId, query.getDeptId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerDealRegistrationPO::getStatus, query.getStatus())
                .like(StringUtils.isNotBlank(query.getKeyword()), FePartnerDealRegistrationPO::getProject, query.getKeyword());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerDealRegistrationPO::getId, FePartnerDealRegistrationPO::getCreateTime);
        Page<FePartnerDealRegistrationPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerDealRegistrationConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FePartnerDealRegistration> selectByPartner(String partner) {
        if (partner == null || partner.isBlank()) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerDealRegistrationPO> wrapper = new LambdaQueryWrapper<FePartnerDealRegistrationPO>()
                .eq(FePartnerDealRegistrationPO::getPartner, partner)
                .eq(FePartnerDealRegistrationPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FePartnerDealRegistrationPO::getCreateTime)
                .orderByDesc(FePartnerDealRegistrationPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerDealRegistrationConverter::toDomain).toList();
    }

    @Override
    public FePartnerDealRegistration selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerDealRegistrationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerDealRegistrationPO::getId, id)
                .eq(FePartnerDealRegistrationPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerDealRegistrationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerDealRegistration entity) {
        FePartnerDealRegistrationPO po = FePartnerDealRegistrationConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerDealRegistration entity) {
        return mapper.updateById(FePartnerDealRegistrationConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerDealRegistrationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerDealRegistrationPO::getId, ids)
                .eq(FePartnerDealRegistrationPO::getDelFlag, NOT_DELETED)
                .set(FePartnerDealRegistrationPO::getDelFlag, DELETED)
                .set(FePartnerDealRegistrationPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAuthorization;
import org.flowengine.partner.domain.query.FePartnerAuthorizationQuery;
import org.flowengine.partner.domain.repository.FePartnerAuthorizationRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerAuthorizationPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerAuthorizationConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerAuthorizationMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 经销授权仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：父伙伴 owner 档子资源，列表收敛 partner_id IN (可访问伙伴集合)，
 * scopePartnerIds 为 null 时不收敛（超管 all）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerAuthorizationRepositoryImpl implements FePartnerAuthorizationRepository {

    private final FePartnerAuthorizationMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerAuthorizationPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("authNo", FePartnerAuthorizationPO::getAuthNo),
            Map.entry("validFrom", FePartnerAuthorizationPO::getValidFrom),
            Map.entry("validTo", FePartnerAuthorizationPO::getValidTo),
            Map.entry("creditLimit", FePartnerAuthorizationPO::getCreditLimit),
            Map.entry("createTime", FePartnerAuthorizationPO::getCreateTime)
    );

    @Override
    public FePartnerAuthorization selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerAuthorizationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerAuthorizationPO::getId, id)
                .eq(FePartnerAuthorizationPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerAuthorizationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerAuthorization> selectPage(int pageNum, int pageSize, FePartnerAuthorizationQuery query,
                                                         List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerAuthorizationPO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerAuthorizationPO::getId, FePartnerAuthorizationPO::getCreateTime);
        Page<FePartnerAuthorizationPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerAuthorizationConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerAuthorization entity) {
        FePartnerAuthorizationPO po = FePartnerAuthorizationConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerAuthorization entity) {
        return mapper.updateById(FePartnerAuthorizationConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerAuthorizationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerAuthorizationPO::getId, ids)
                .eq(FePartnerAuthorizationPO::getDelFlag, NOT_DELETED)
                .set(FePartnerAuthorizationPO::getDelFlag, DELETED)
                .set(FePartnerAuthorizationPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<FePartnerAuthorization> selectByPartnerId(Long partnerId) {
        if (partnerId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerAuthorizationPO> wrapper = new LambdaQueryWrapper<FePartnerAuthorizationPO>()
                .eq(FePartnerAuthorizationPO::getPartnerId, partnerId)
                .eq(FePartnerAuthorizationPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FePartnerAuthorizationPO::getCreateTime)
                .orderByDesc(FePartnerAuthorizationPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerAuthorizationConverter::toDomain).toList();
    }

    @Override
    public List<FePartnerAuthorization> selectByPartnerIds(List<Long> partnerIds) {
        if (partnerIds != null && partnerIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerAuthorizationPO> wrapper = new LambdaQueryWrapper<FePartnerAuthorizationPO>()
                .eq(FePartnerAuthorizationPO::getDelFlag, NOT_DELETED)
                .in(partnerIds != null, FePartnerAuthorizationPO::getPartnerId, partnerIds)
                .orderByDesc(FePartnerAuthorizationPO::getCreateTime)
                .orderByDesc(FePartnerAuthorizationPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerAuthorizationConverter::toDomain).toList();
    }

    @Override
    public long countAll() {
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerAuthorizationPO>()
                .eq(FePartnerAuthorizationPO::getDelFlag, NOT_DELETED));
        return count == null ? 0L : count;
    }

    private LambdaQueryWrapper<FePartnerAuthorizationPO> buildWrapper(FePartnerAuthorizationQuery query,
                                                                      List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerAuthorizationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerAuthorizationPO::getDelFlag, NOT_DELETED);
        wrapper.in(scopePartnerIds != null, FePartnerAuthorizationPO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerAuthorizationPO::getPartnerId, query.getPartnerId())
                .like(StringUtils.isNotBlank(query.getKeyword()), FePartnerAuthorizationPO::getAuthNo, query.getKeyword())
                .eq(StringUtils.isNotBlank(query.getGrade()), FePartnerAuthorizationPO::getGrade, query.getGrade())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerAuthorizationPO::getStatus, query.getStatus());
        return wrapper;
    }
}
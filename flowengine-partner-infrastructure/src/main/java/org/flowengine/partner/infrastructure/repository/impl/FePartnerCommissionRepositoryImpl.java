package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCommission;
import org.flowengine.partner.domain.query.FePartnerCommissionQuery;
import org.flowengine.partner.domain.repository.FePartnerCommissionRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerCommissionPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerCommissionConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerCommissionMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 佣金快照仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerCommissionRepositoryImpl implements FePartnerCommissionRepository {

    private final FePartnerCommissionMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerCommissionPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("partner", FePartnerCommissionPO::getPartner),
            Map.entry("deal", FePartnerCommissionPO::getDeal),
            Map.entry("amount", FePartnerCommissionPO::getAmount),
            Map.entry("rate", FePartnerCommissionPO::getRate),
            Map.entry("status", FePartnerCommissionPO::getStatus),
            Map.entry("createTime", FePartnerCommissionPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerCommission> selectPage(int pageNum, int pageSize, FePartnerCommissionQuery query) {
        LambdaQueryWrapper<FePartnerCommissionPO> wrapper = new LambdaQueryWrapper<FePartnerCommissionPO>()
                .eq(FePartnerCommissionPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerCommissionPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerCommissionPO::getDeptId, query.getDeptId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerCommissionPO::getStatus, query.getStatus())
                .like(StringUtils.isNotBlank(query.getKeyword()), FePartnerCommissionPO::getDeal, query.getKeyword());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerCommissionPO::getId, FePartnerCommissionPO::getCreateTime);
        Page<FePartnerCommissionPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerCommissionConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FePartnerCommission> selectByPartner(String partner) {
        if (partner == null || partner.isBlank()) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerCommissionPO> wrapper = new LambdaQueryWrapper<FePartnerCommissionPO>()
                .eq(FePartnerCommissionPO::getPartner, partner)
                .eq(FePartnerCommissionPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FePartnerCommissionPO::getCreateTime)
                .orderByDesc(FePartnerCommissionPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerCommissionConverter::toDomain).toList();
    }

    @Override
    public FePartnerCommission selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerCommissionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerCommissionPO::getId, id)
                .eq(FePartnerCommissionPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerCommissionConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerCommission entity) {
        FePartnerCommissionPO po = FePartnerCommissionConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerCommission entity) {
        return mapper.updateById(FePartnerCommissionConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerCommissionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerCommissionPO::getId, ids)
                .eq(FePartnerCommissionPO::getDelFlag, NOT_DELETED)
                .set(FePartnerCommissionPO::getDelFlag, DELETED)
                .set(FePartnerCommissionPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
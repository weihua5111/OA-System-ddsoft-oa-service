package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentivePolicy;
import org.flowengine.partner.domain.query.FePartnerIncentivePolicyQuery;
import org.flowengine.partner.domain.repository.FePartnerIncentivePolicyRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerIncentivePolicyPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerIncentivePolicyConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerIncentivePolicyMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 激励政策仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：company 档；selectByIds 供成本 byType 归集（只查未删除）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerIncentivePolicyRepositoryImpl implements FePartnerIncentivePolicyRepository {

    private final FePartnerIncentivePolicyMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerIncentivePolicyPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("name", FePartnerIncentivePolicyPO::getName),
            Map.entry("type", FePartnerIncentivePolicyPO::getType),
            Map.entry("period", FePartnerIncentivePolicyPO::getPeriod),
            Map.entry("status", FePartnerIncentivePolicyPO::getStatus),
            Map.entry("budget", FePartnerIncentivePolicyPO::getBudget),
            Map.entry("createTime", FePartnerIncentivePolicyPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerIncentivePolicy> selectPage(int pageNum, int pageSize, FePartnerIncentivePolicyQuery query) {
        LambdaQueryWrapper<FePartnerIncentivePolicyPO> wrapper = new LambdaQueryWrapper<FePartnerIncentivePolicyPO>()
                .eq(FePartnerIncentivePolicyPO::getDelFlag, NOT_DELETED)
                .like(StringUtils.isNotBlank(query.getKeyword()), FePartnerIncentivePolicyPO::getName, query.getKeyword())
                .eq(StringUtils.isNotBlank(query.getType()), FePartnerIncentivePolicyPO::getType, query.getType())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerIncentivePolicyPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getPeriod()), FePartnerIncentivePolicyPO::getPeriod, query.getPeriod());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerIncentivePolicyPO::getId, FePartnerIncentivePolicyPO::getCreateTime);
        Page<FePartnerIncentivePolicyPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerIncentivePolicyConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerIncentivePolicy selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerIncentivePolicyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerIncentivePolicyPO::getId, id)
                .eq(FePartnerIncentivePolicyPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerIncentivePolicyConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerIncentivePolicy> selectByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerIncentivePolicyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FePartnerIncentivePolicyPO::getId, ids)
                .eq(FePartnerIncentivePolicyPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(FePartnerIncentivePolicyConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerIncentivePolicy entity) {
        FePartnerIncentivePolicyPO po = FePartnerIncentivePolicyConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerIncentivePolicy entity) {
        return mapper.updateById(FePartnerIncentivePolicyConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerIncentivePolicyPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerIncentivePolicyPO::getId, ids)
                .eq(FePartnerIncentivePolicyPO::getDelFlag, NOT_DELETED)
                .set(FePartnerIncentivePolicyPO::getDelFlag, DELETED)
                .set(FePartnerIncentivePolicyPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}

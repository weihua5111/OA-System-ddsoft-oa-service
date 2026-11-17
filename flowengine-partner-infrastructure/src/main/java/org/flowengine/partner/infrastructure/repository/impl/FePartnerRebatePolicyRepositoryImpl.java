package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRebatePolicy;
import org.flowengine.partner.domain.query.FePartnerRebatePolicyQuery;
import org.flowengine.partner.domain.repository.FePartnerRebatePolicyRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerRebatePolicyPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerRebatePolicyConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerRebatePolicyMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 返利政策仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：company 档，无归属过滤。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerRebatePolicyRepositoryImpl implements FePartnerRebatePolicyRepository {

    private final FePartnerRebatePolicyMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerRebatePolicyPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("name", FePartnerRebatePolicyPO::getName),
            Map.entry("type", FePartnerRebatePolicyPO::getType),
            Map.entry("period", FePartnerRebatePolicyPO::getPeriod),
            Map.entry("status", FePartnerRebatePolicyPO::getStatus),
            Map.entry("createTime", FePartnerRebatePolicyPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerRebatePolicy> selectPage(int pageNum, int pageSize, FePartnerRebatePolicyQuery query) {
        LambdaQueryWrapper<FePartnerRebatePolicyPO> wrapper = new LambdaQueryWrapper<FePartnerRebatePolicyPO>()
                .eq(FePartnerRebatePolicyPO::getDelFlag, NOT_DELETED)
                .like(StringUtils.isNotBlank(query.getKeyword()), FePartnerRebatePolicyPO::getName, query.getKeyword())
                .eq(StringUtils.isNotBlank(query.getType()), FePartnerRebatePolicyPO::getType, query.getType())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerRebatePolicyPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getPeriod()), FePartnerRebatePolicyPO::getPeriod, query.getPeriod());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerRebatePolicyPO::getId, FePartnerRebatePolicyPO::getCreateTime);
        Page<FePartnerRebatePolicyPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerRebatePolicyConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerRebatePolicy selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerRebatePolicyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerRebatePolicyPO::getId, id)
                .eq(FePartnerRebatePolicyPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerRebatePolicyConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerRebatePolicy entity) {
        FePartnerRebatePolicyPO po = FePartnerRebatePolicyConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerRebatePolicy entity) {
        return mapper.updateById(FePartnerRebatePolicyConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerRebatePolicyPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerRebatePolicyPO::getId, ids)
                .eq(FePartnerRebatePolicyPO::getDelFlag, NOT_DELETED)
                .set(FePartnerRebatePolicyPO::getDelFlag, DELETED)
                .set(FePartnerRebatePolicyPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}

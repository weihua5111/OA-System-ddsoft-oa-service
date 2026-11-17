package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerEngagementMetric;
import org.flowengine.partner.domain.query.FePartnerEngagementMetricQuery;
import org.flowengine.partner.domain.repository.FePartnerEngagementMetricRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerEngagementMetricPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerEngagementMetricConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerEngagementMetricMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 伙伴参与度指标仓储实现。
 * 20261116-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）。
 * 列表收敛 partner_id IN (可访问伙伴集合)：scopePartnerIds 为 null 时不收敛（超管 all）。
 * 本资源是 health 健康度行的键，selectByPartnerIds 供批量加载。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerEngagementMetricRepositoryImpl implements FePartnerEngagementMetricRepository {

    private final FePartnerEngagementMetricMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerEngagementMetricPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("activeScore", FePartnerEngagementMetricPO::getActiveScore),
            Map.entry("loginDays", FePartnerEngagementMetricPO::getLoginDays),
            Map.entry("createTime", FePartnerEngagementMetricPO::getCreateTime)
    );

    @Override
    public FePartnerEngagementMetric selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerEngagementMetricPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerEngagementMetricPO::getId, id)
                .eq(FePartnerEngagementMetricPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerEngagementMetricConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerEngagementMetric> selectPage(int pageNum, int pageSize, FePartnerEngagementMetricQuery query,
                                                            List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerEngagementMetricPO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerEngagementMetricPO::getId, FePartnerEngagementMetricPO::getCreateTime);
        Page<FePartnerEngagementMetricPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerEngagementMetricConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerEngagementMetric entity) {
        FePartnerEngagementMetricPO po = FePartnerEngagementMetricConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerEngagementMetric entity) {
        return mapper.updateById(FePartnerEngagementMetricConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerEngagementMetricPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerEngagementMetricPO::getId, ids)
                .eq(FePartnerEngagementMetricPO::getDelFlag, NOT_DELETED)
                .set(FePartnerEngagementMetricPO::getDelFlag, DELETED)
                .set(FePartnerEngagementMetricPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<FePartnerEngagementMetric> selectByPartnerIds(List<Long> partnerIds) {
        if (partnerIds != null && partnerIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerEngagementMetricPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerEngagementMetricPO::getDelFlag, NOT_DELETED)
                .in(partnerIds != null, FePartnerEngagementMetricPO::getPartnerId, partnerIds)
                .orderByAsc(FePartnerEngagementMetricPO::getCreateTime)
                .orderByAsc(FePartnerEngagementMetricPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerEngagementMetricConverter::toDomain).toList();
    }

    private LambdaQueryWrapper<FePartnerEngagementMetricPO> buildWrapper(FePartnerEngagementMetricQuery query,
                                                                         List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerEngagementMetricPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerEngagementMetricPO::getDelFlag, NOT_DELETED);
        wrapper.in(scopePartnerIds != null, FePartnerEngagementMetricPO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerEngagementMetricPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getPeriod()), FePartnerEngagementMetricPO::getPeriod, query.getPeriod())
                .eq(StringUtils.isNotBlank(query.getLevel()), FePartnerEngagementMetricPO::getLevel, query.getLevel());
        return wrapper;
    }
}

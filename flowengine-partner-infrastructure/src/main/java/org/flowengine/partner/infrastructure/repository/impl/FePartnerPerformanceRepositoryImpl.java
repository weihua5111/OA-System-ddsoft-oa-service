package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPerformance;
import org.flowengine.partner.domain.query.FePartnerPerformanceQuery;
import org.flowengine.partner.domain.repository.FePartnerPerformanceRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPerformancePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPerformanceConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPerformanceMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 绩效快照仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerPerformanceRepositoryImpl implements FePartnerPerformanceRepository {

    private final FePartnerPerformanceMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerPerformancePO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("supplier", FePartnerPerformancePO::getSupplier),
            Map.entry("q", FePartnerPerformancePO::getQ),
            Map.entry("c", FePartnerPerformancePO::getC),
            Map.entry("d", FePartnerPerformancePO::getD),
            Map.entry("s", FePartnerPerformancePO::getS),
            Map.entry("total", FePartnerPerformancePO::getTotal),
            Map.entry("grade", FePartnerPerformancePO::getGrade),
            Map.entry("trend", FePartnerPerformancePO::getTrend),
            Map.entry("createTime", FePartnerPerformancePO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerPerformance> selectPage(int pageNum, int pageSize, FePartnerPerformanceQuery query) {
        LambdaQueryWrapper<FePartnerPerformancePO> wrapper = new LambdaQueryWrapper<FePartnerPerformancePO>()
                .eq(FePartnerPerformancePO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerPerformancePO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerPerformancePO::getDeptId, query.getDeptId())
                .like(StringUtils.isNotBlank(query.getKeyword()), FePartnerPerformancePO::getSupplier, query.getKeyword());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerPerformancePO::getId, FePartnerPerformancePO::getCreateTime);
        Page<FePartnerPerformancePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerPerformanceConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPerformance selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPerformancePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPerformancePO::getId, id)
                .eq(FePartnerPerformancePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPerformanceConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerPerformance entity) {
        FePartnerPerformancePO po = FePartnerPerformanceConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerPerformance entity) {
        return mapper.updateById(FePartnerPerformanceConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerPerformancePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerPerformancePO::getId, ids)
                .eq(FePartnerPerformancePO::getDelFlag, NOT_DELETED)
                .set(FePartnerPerformancePO::getDelFlag, DELETED)
                .set(FePartnerPerformancePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
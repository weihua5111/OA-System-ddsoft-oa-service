package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerStockReport;
import org.flowengine.partner.domain.repository.FePartnerStockReportRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerStockReportPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerStockReportConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerStockReportMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 库存报表仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerStockReportRepositoryImpl implements FePartnerStockReportRepository {

    private final FePartnerStockReportMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerStockReportPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("dealer", FePartnerStockReportPO::getDealer),
            Map.entry("period", FePartnerStockReportPO::getPeriod),
            Map.entry("stock", FePartnerStockReportPO::getStock),
            Map.entry("slowMoving", FePartnerStockReportPO::getSlowMoving),
            Map.entry("health", FePartnerStockReportPO::getHealth),
            Map.entry("createTime", FePartnerStockReportPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerStockReport> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                 String keyword, String period, String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerStockReportPO> wrapper = new LambdaQueryWrapper<FePartnerStockReportPO>()
                .eq(FePartnerStockReportPO::getDelFlag, NOT_DELETED)
                .eq(ownerId != null, FePartnerStockReportPO::getOwnerId, ownerId)
                .eq(deptId != null, FePartnerStockReportPO::getDeptId, deptId)
                .like(StringUtils.isNotBlank(keyword), FePartnerStockReportPO::getDealer, keyword)
                .eq(StringUtils.isNotBlank(period), FePartnerStockReportPO::getPeriod, period);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
                FePartnerStockReportPO::getId, FePartnerStockReportPO::getCreateTime);
        Page<FePartnerStockReportPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerStockReportConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FePartnerStockReport> selectByDealer(String dealer) {
        if (dealer == null || dealer.isBlank()) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerStockReportPO> wrapper = new LambdaQueryWrapper<FePartnerStockReportPO>()
                .eq(FePartnerStockReportPO::getDealer, dealer)
                .eq(FePartnerStockReportPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FePartnerStockReportPO::getCreateTime)
                .orderByDesc(FePartnerStockReportPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerStockReportConverter::toDomain).toList();
    }

    @Override
    public FePartnerStockReport selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerStockReportPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerStockReportPO::getId, id)
                .eq(FePartnerStockReportPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerStockReportConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerStockReport entity) {
        FePartnerStockReportPO po = FePartnerStockReportConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerStockReport entity) {
        return mapper.updateById(FePartnerStockReportConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerStockReportPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerStockReportPO::getId, ids)
                .eq(FePartnerStockReportPO::getDelFlag, NOT_DELETED)
                .set(FePartnerStockReportPO::getDelFlag, DELETED)
                .set(FePartnerStockReportPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
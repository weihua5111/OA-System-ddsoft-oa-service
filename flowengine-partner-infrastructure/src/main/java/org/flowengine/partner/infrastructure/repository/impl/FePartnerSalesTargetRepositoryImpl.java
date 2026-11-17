package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSalesTarget;
import org.flowengine.partner.domain.repository.FePartnerSalesTargetRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerSalesTargetPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerSalesTargetConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerSalesTargetMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 销售目标仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerSalesTargetRepositoryImpl implements FePartnerSalesTargetRepository {

    private final FePartnerSalesTargetMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerSalesTargetPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("dealer", FePartnerSalesTargetPO::getDealer),
            Map.entry("period", FePartnerSalesTargetPO::getPeriod),
            Map.entry("target", FePartnerSalesTargetPO::getTarget),
            Map.entry("achieved", FePartnerSalesTargetPO::getAchieved),
            Map.entry("createTime", FePartnerSalesTargetPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerSalesTarget> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                 String keyword, String period, Long partnerId,
                                                 String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerSalesTargetPO> wrapper = new LambdaQueryWrapper<FePartnerSalesTargetPO>()
                .eq(FePartnerSalesTargetPO::getDelFlag, NOT_DELETED)
                .eq(ownerId != null, FePartnerSalesTargetPO::getOwnerId, ownerId)
                .eq(deptId != null, FePartnerSalesTargetPO::getDeptId, deptId)
                .like(StringUtils.isNotBlank(keyword), FePartnerSalesTargetPO::getDealer, keyword)
                .eq(StringUtils.isNotBlank(period), FePartnerSalesTargetPO::getPeriod, period)
                .eq(partnerId != null, FePartnerSalesTargetPO::getPartnerId, partnerId);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
                FePartnerSalesTargetPO::getId, FePartnerSalesTargetPO::getCreateTime);
        Page<FePartnerSalesTargetPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerSalesTargetConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerSalesTarget selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerSalesTargetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerSalesTargetPO::getId, id)
                .eq(FePartnerSalesTargetPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerSalesTargetConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerSalesTarget> selectByPartnerIdAndPeriod(Long partnerId, String period) {
        if (partnerId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerSalesTargetPO> wrapper = new LambdaQueryWrapper<FePartnerSalesTargetPO>()
                .eq(FePartnerSalesTargetPO::getPartnerId, partnerId)
                .eq(StringUtils.isNotBlank(period), FePartnerSalesTargetPO::getPeriod, period)
                .eq(FePartnerSalesTargetPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerSalesTargetPO::getCreateTime)
                .orderByAsc(FePartnerSalesTargetPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerSalesTargetConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerSalesTarget entity) {
        FePartnerSalesTargetPO po = FePartnerSalesTargetConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerSalesTarget entity) {
        return mapper.updateById(FePartnerSalesTargetConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerSalesTargetPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerSalesTargetPO::getId, ids)
                .eq(FePartnerSalesTargetPO::getDelFlag, NOT_DELETED)
                .set(FePartnerSalesTargetPO::getDelFlag, DELETED)
                .set(FePartnerSalesTargetPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
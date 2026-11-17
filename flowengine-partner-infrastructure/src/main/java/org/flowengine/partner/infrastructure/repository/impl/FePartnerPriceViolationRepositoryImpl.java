package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceViolation;
import org.flowengine.partner.domain.repository.FePartnerPriceViolationRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPriceViolationPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPriceViolationConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPriceViolationMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 价格稽查违规仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerPriceViolationRepositoryImpl implements FePartnerPriceViolationRepository {

    private final FePartnerPriceViolationMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerPriceViolationPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("dealer", FePartnerPriceViolationPO::getDealer),
            Map.entry("type", FePartnerPriceViolationPO::getType),
            Map.entry("batch", FePartnerPriceViolationPO::getBatch),
            Map.entry("region", FePartnerPriceViolationPO::getRegion),
            Map.entry("createTime", FePartnerPriceViolationPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerPriceViolation> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                    String keyword, String status, String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerPriceViolationPO> wrapper = new LambdaQueryWrapper<FePartnerPriceViolationPO>()
                .eq(FePartnerPriceViolationPO::getDelFlag, NOT_DELETED)
                .eq(ownerId != null, FePartnerPriceViolationPO::getOwnerId, ownerId)
                .eq(deptId != null, FePartnerPriceViolationPO::getDeptId, deptId)
                .eq(StringUtils.isNotBlank(status), FePartnerPriceViolationPO::getStatus, status)
                .and(StringUtils.isNotBlank(keyword), w -> w
                        .like(FePartnerPriceViolationPO::getDealer, keyword)
                        .or().like(FePartnerPriceViolationPO::getType, keyword)
                        .or().like(FePartnerPriceViolationPO::getBatch, keyword)
                        .or().like(FePartnerPriceViolationPO::getRegion, keyword));
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
                FePartnerPriceViolationPO::getId, FePartnerPriceViolationPO::getCreateTime);
        Page<FePartnerPriceViolationPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerPriceViolationConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPriceViolation selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPriceViolationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPriceViolationPO::getId, id)
                .eq(FePartnerPriceViolationPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPriceViolationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerPriceViolation entity) {
        FePartnerPriceViolationPO po = FePartnerPriceViolationConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerPriceViolation entity) {
        return mapper.updateById(FePartnerPriceViolationConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerPriceViolationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerPriceViolationPO::getId, ids)
                .eq(FePartnerPriceViolationPO::getDelFlag, NOT_DELETED)
                .set(FePartnerPriceViolationPO::getDelFlag, DELETED)
                .set(FePartnerPriceViolationPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
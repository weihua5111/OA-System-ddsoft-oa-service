package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderDeposit;
import org.flowengine.partner.procurement.domain.query.FeTenderDepositQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderDepositRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderDepositPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderDepositConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderDepositMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 投标保证金仓储实现（06 卷）。20261117-chenweihua：经报名关联供应商；selectAll 供逾期未退指标；零裸 SQL。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderDepositRepositoryImpl implements FeTenderDepositRepository {

    private final FeTenderDepositMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FeTenderDepositPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("amount", FeTenderDepositPO::getAmount),
            Map.entry("status", FeTenderDepositPO::getStatus),
            Map.entry("paidAt", FeTenderDepositPO::getPaidAt),
            Map.entry("createTime", FeTenderDepositPO::getCreateTime)
    );

    @Override
    public FeTenderDeposit selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderDepositPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderDepositPO::getId, id).eq(FeTenderDepositPO::getDelFlag, NOT_DELETED);
        return FeTenderDepositConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderDeposit> selectPage(int pageNum, int pageSize, FeTenderDepositQuery query) {
        LambdaQueryWrapper<FeTenderDepositPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderDepositPO::getId, FeTenderDepositPO::getCreateTime);
        Page<FeTenderDepositPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderDepositConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderDeposit> selectAll() {
        LambdaQueryWrapper<FeTenderDepositPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderDepositPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderDepositPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderDepositConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderDeposit> selectByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderDepositPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderDepositPO::getDelFlag, NOT_DELETED).in(FeTenderDepositPO::getId, ids)
                .orderByAsc(FeTenderDepositPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderDepositConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderDeposit> selectByRegistrationId(Long registrationId) {
        if (registrationId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderDepositPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderDepositPO::getDelFlag, NOT_DELETED)
                .eq(FeTenderDepositPO::getRegistrationId, registrationId)
                .orderByAsc(FeTenderDepositPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderDepositConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderDeposit> selectByRegistrationIds(Collection<Long> registrationIds) {
        if (registrationIds == null || registrationIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderDepositPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderDepositPO::getDelFlag, NOT_DELETED)
                .in(FeTenderDepositPO::getRegistrationId, registrationIds)
                .orderByAsc(FeTenderDepositPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderDepositConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderDeposit entity) {
        FeTenderDepositPO po = FeTenderDepositConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderDeposit entity) {
        return mapper.updateById(FeTenderDepositConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FeTenderDepositPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FeTenderDepositPO::getId, ids).eq(FeTenderDepositPO::getDelFlag, NOT_DELETED)
                .set(FeTenderDepositPO::getDelFlag, DELETED)
                .set(FeTenderDepositPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FeTenderDepositPO> buildWrapper(FeTenderDepositQuery query) {
        LambdaQueryWrapper<FeTenderDepositPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderDepositPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getRegistrationId() != null, FeTenderDepositPO::getRegistrationId, query.getRegistrationId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeTenderDepositPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getMethod()), FeTenderDepositPO::getMethod, query.getMethod());
        return wrapper;
    }
}
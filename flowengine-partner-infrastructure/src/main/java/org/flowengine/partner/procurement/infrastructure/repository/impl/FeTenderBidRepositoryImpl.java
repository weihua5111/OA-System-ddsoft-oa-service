package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.query.FeTenderBidQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderBidPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderBidConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderBidMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 投标仓储实现（06 卷）。20261117-chenweihua：@Version 乐观锁由 updateById 自动处理（冲突返回 0）；零裸 SQL。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderBidRepositoryImpl implements FeTenderBidRepository {

    private final FeTenderBidMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FeTenderBidPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("quoteAmount", FeTenderBidPO::getQuoteAmount),
            Map.entry("status", FeTenderBidPO::getStatus),
            Map.entry("submittedAt", FeTenderBidPO::getSubmittedAt),
            Map.entry("version", FeTenderBidPO::getVersion),
            Map.entry("createTime", FeTenderBidPO::getCreateTime)
    );

    @Override
    public FeTenderBid selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderBidPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderBidPO::getId, id).eq(FeTenderBidPO::getDelFlag, NOT_DELETED);
        return FeTenderBidConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderBid> selectPage(int pageNum, int pageSize, FeTenderBidQuery query) {
        LambdaQueryWrapper<FeTenderBidPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderBidPO::getId, FeTenderBidPO::getCreateTime);
        Page<FeTenderBidPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderBidConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderBid> selectAll() {
        LambdaQueryWrapper<FeTenderBidPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderBidPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderBidPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderBidConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderBid> selectByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderBidPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderBidPO::getDelFlag, NOT_DELETED).in(FeTenderBidPO::getId, ids)
                .orderByAsc(FeTenderBidPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderBidConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderBid> selectByLotId(Long lotId) {
        if (lotId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderBidPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderBidPO::getDelFlag, NOT_DELETED).eq(FeTenderBidPO::getLotId, lotId)
                .orderByAsc(FeTenderBidPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderBidConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderBid> selectBySupplierId(Long supplierId) {
        if (supplierId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderBidPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderBidPO::getDelFlag, NOT_DELETED).eq(FeTenderBidPO::getSupplierId, supplierId)
                .orderByAsc(FeTenderBidPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderBidConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderBid> selectByRegistrationId(Long registrationId) {
        if (registrationId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderBidPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderBidPO::getDelFlag, NOT_DELETED)
                .eq(FeTenderBidPO::getRegistrationId, registrationId)
                .orderByAsc(FeTenderBidPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderBidConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderBid> selectByLotIdAndSupplierId(Long lotId, Long supplierId) {
        if (lotId == null || supplierId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderBidPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderBidPO::getDelFlag, NOT_DELETED)
                .eq(FeTenderBidPO::getLotId, lotId)
                .eq(FeTenderBidPO::getSupplierId, supplierId)
                .orderByAsc(FeTenderBidPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderBidConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderBid entity) {
        FeTenderBidPO po = FeTenderBidConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderBid entity) {
        return mapper.updateById(FeTenderBidConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FeTenderBidPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FeTenderBidPO::getId, ids).eq(FeTenderBidPO::getDelFlag, NOT_DELETED)
                .set(FeTenderBidPO::getDelFlag, DELETED)
                .set(FeTenderBidPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FeTenderBidPO> buildWrapper(FeTenderBidQuery query) {
        LambdaQueryWrapper<FeTenderBidPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderBidPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getProjectId() != null, FeTenderBidPO::getProjectId, query.getProjectId())
                .eq(query.getLotId() != null, FeTenderBidPO::getLotId, query.getLotId())
                .eq(query.getSupplierId() != null, FeTenderBidPO::getSupplierId, query.getSupplierId())
                .eq(query.getRegistrationId() != null, FeTenderBidPO::getRegistrationId, query.getRegistrationId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeTenderBidPO::getStatus, query.getStatus());
        return wrapper;
    }
}
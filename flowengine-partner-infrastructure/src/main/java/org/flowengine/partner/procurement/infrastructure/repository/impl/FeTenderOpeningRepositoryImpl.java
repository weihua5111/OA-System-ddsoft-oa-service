package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderOpening;
import org.flowengine.partner.procurement.domain.query.FeTenderOpeningQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderOpeningRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderOpeningPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderOpeningConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderOpeningMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 开标记录仓储实现（06 卷）。20261117-chenweihua：每标段一份；selectAll 供废标率/已开标标段数指标；零裸 SQL。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderOpeningRepositoryImpl implements FeTenderOpeningRepository {

    private final FeTenderOpeningMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FeTenderOpeningPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("openedAt", FeTenderOpeningPO::getOpenedAt),
            Map.entry("createTime", FeTenderOpeningPO::getCreateTime)
    );

    @Override
    public FeTenderOpening selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderOpeningPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderOpeningPO::getId, id).eq(FeTenderOpeningPO::getDelFlag, NOT_DELETED);
        return FeTenderOpeningConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderOpening> selectPage(int pageNum, int pageSize, FeTenderOpeningQuery query) {
        LambdaQueryWrapper<FeTenderOpeningPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderOpeningPO::getId, FeTenderOpeningPO::getOpenedAt);
        Page<FeTenderOpeningPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderOpeningConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderOpening> selectAll() {
        LambdaQueryWrapper<FeTenderOpeningPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderOpeningPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderOpeningPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderOpeningConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderOpening> selectByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderOpeningPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderOpeningPO::getDelFlag, NOT_DELETED).in(FeTenderOpeningPO::getId, ids)
                .orderByAsc(FeTenderOpeningPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderOpeningConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderOpening> selectByLotId(Long lotId) {
        if (lotId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderOpeningPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderOpeningPO::getDelFlag, NOT_DELETED).eq(FeTenderOpeningPO::getLotId, lotId)
                .orderByAsc(FeTenderOpeningPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderOpeningConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderOpening entity) {
        FeTenderOpeningPO po = FeTenderOpeningConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderOpening entity) {
        return mapper.updateById(FeTenderOpeningConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FeTenderOpeningPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FeTenderOpeningPO::getId, ids).eq(FeTenderOpeningPO::getDelFlag, NOT_DELETED)
                .set(FeTenderOpeningPO::getDelFlag, DELETED)
                .set(FeTenderOpeningPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FeTenderOpeningPO> buildWrapper(FeTenderOpeningQuery query) {
        LambdaQueryWrapper<FeTenderOpeningPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderOpeningPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getProjectId() != null, FeTenderOpeningPO::getProjectId, query.getProjectId())
                .eq(query.getLotId() != null, FeTenderOpeningPO::getLotId, query.getLotId());
        return wrapper;
    }
}
package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.query.FeTenderAwardQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderAwardRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderAwardPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderAwardConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderAwardMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 定标仓储实现（06 卷）。20261117-chenweihua：每标段一条；selectByLotId 非唯一单条用 selectList+findFirst；selectAll 供成交/集中度指标。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderAwardRepositoryImpl implements FeTenderAwardRepository {

    private final FeTenderAwardMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FeTenderAwardPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("awardAmount", FeTenderAwardPO::getAwardAmount),
            Map.entry("status", FeTenderAwardPO::getStatus),
            Map.entry("publicityStart", FeTenderAwardPO::getPublicityStart),
            Map.entry("createTime", FeTenderAwardPO::getCreateTime)
    );

    @Override
    public FeTenderAward selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderAwardPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderAwardPO::getId, id).eq(FeTenderAwardPO::getDelFlag, NOT_DELETED);
        return FeTenderAwardConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderAward> selectPage(int pageNum, int pageSize, FeTenderAwardQuery query) {
        LambdaQueryWrapper<FeTenderAwardPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderAwardPO::getId, FeTenderAwardPO::getCreateTime);
        Page<FeTenderAwardPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderAwardConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderAward> selectAll() {
        LambdaQueryWrapper<FeTenderAwardPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderAwardPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderAwardPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderAwardConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderAward> selectByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderAwardPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderAwardPO::getDelFlag, NOT_DELETED).in(FeTenderAwardPO::getId, ids)
                .orderByAsc(FeTenderAwardPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderAwardConverter::toDomain).toList();
    }

    @Override
    public FeTenderAward selectByLotId(Long lotId) {
        if (lotId == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderAwardPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderAwardPO::getDelFlag, NOT_DELETED).eq(FeTenderAwardPO::getLotId, lotId)
                .orderByAsc(FeTenderAwardPO::getId);
        return mapper.selectList(wrapper).stream().findFirst()
                .map(FeTenderAwardConverter::toDomain).orElse(null);
    }

    @Override
    public List<FeTenderAward> selectByLotIds(Collection<Long> lotIds) {
        if (lotIds == null || lotIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderAwardPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderAwardPO::getDelFlag, NOT_DELETED).in(FeTenderAwardPO::getLotId, lotIds)
                .orderByAsc(FeTenderAwardPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderAwardConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderAward entity) {
        FeTenderAwardPO po = FeTenderAwardConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderAward entity) {
        return mapper.updateById(FeTenderAwardConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FeTenderAwardPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FeTenderAwardPO::getId, ids).eq(FeTenderAwardPO::getDelFlag, NOT_DELETED)
                .set(FeTenderAwardPO::getDelFlag, DELETED)
                .set(FeTenderAwardPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FeTenderAwardPO> buildWrapper(FeTenderAwardQuery query) {
        LambdaQueryWrapper<FeTenderAwardPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderAwardPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getProjectId() != null, FeTenderAwardPO::getProjectId, query.getProjectId())
                .eq(query.getLotId() != null, FeTenderAwardPO::getLotId, query.getLotId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeTenderAwardPO::getStatus, query.getStatus());
        return wrapper;
    }
}
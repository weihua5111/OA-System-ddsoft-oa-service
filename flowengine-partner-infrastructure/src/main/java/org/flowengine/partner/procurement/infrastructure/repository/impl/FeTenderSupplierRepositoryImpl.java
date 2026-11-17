package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.query.FeTenderSupplierQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderSupplierPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderSupplierConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderSupplierMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 投标供应商仓储实现（06 卷）。20261117-chenweihua：selectAll 供黑名单数/集中度指标；blacklisted Boolean 过滤；零裸 SQL。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderSupplierRepositoryImpl implements FeTenderSupplierRepository {

    private final FeTenderSupplierMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FeTenderSupplierPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("name", FeTenderSupplierPO::getName),
            Map.entry("grade", FeTenderSupplierPO::getGrade),
            Map.entry("creditScore", FeTenderSupplierPO::getCreditScore),
            Map.entry("createTime", FeTenderSupplierPO::getCreateTime)
    );

    @Override
    public FeTenderSupplier selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderSupplierPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderSupplierPO::getId, id).eq(FeTenderSupplierPO::getDelFlag, NOT_DELETED);
        return FeTenderSupplierConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderSupplier> selectPage(int pageNum, int pageSize, FeTenderSupplierQuery query) {
        LambdaQueryWrapper<FeTenderSupplierPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderSupplierPO::getId, FeTenderSupplierPO::getCreateTime);
        Page<FeTenderSupplierPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderSupplierConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderSupplier> selectAll() {
        LambdaQueryWrapper<FeTenderSupplierPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderSupplierPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderSupplierPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderSupplierConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderSupplier> selectByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderSupplierPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderSupplierPO::getDelFlag, NOT_DELETED).in(FeTenderSupplierPO::getId, ids)
                .orderByAsc(FeTenderSupplierPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderSupplierConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderSupplier entity) {
        FeTenderSupplierPO po = FeTenderSupplierConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderSupplier entity) {
        return mapper.updateById(FeTenderSupplierConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FeTenderSupplierPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FeTenderSupplierPO::getId, ids).eq(FeTenderSupplierPO::getDelFlag, NOT_DELETED)
                .set(FeTenderSupplierPO::getDelFlag, DELETED)
                .set(FeTenderSupplierPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FeTenderSupplierPO> buildWrapper(FeTenderSupplierQuery query) {
        LambdaQueryWrapper<FeTenderSupplierPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderSupplierPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getGrade()), FeTenderSupplierPO::getGrade, query.getGrade())
                .eq(query.getBlacklisted() != null, FeTenderSupplierPO::getBlacklisted, query.getBlacklisted())
                .eq(StringUtils.isNotBlank(query.getOrgType()), FeTenderSupplierPO::getOrgType, query.getOrgType())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FeTenderSupplierPO::getName, query.getKeyword())
                        .or().like(FeTenderSupplierPO::getShortName, query.getKeyword()));
        return wrapper;
    }
}
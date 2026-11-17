package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderHelp;
import org.flowengine.partner.procurement.domain.query.FeTenderHelpQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderHelpRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderHelpPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderHelpConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderHelpMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 帮助中心仓储实现（06 卷）。20261117-chenweihua：零裸 SQL。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderHelpRepositoryImpl implements FeTenderHelpRepository {

    private final FeTenderHelpMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FeTenderHelpPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("label", FeTenderHelpPO::getLabel),
            Map.entry("createTime", FeTenderHelpPO::getCreateTime)
    );

    @Override
    public FeTenderHelp selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderHelpPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderHelpPO::getId, id).eq(FeTenderHelpPO::getDelFlag, NOT_DELETED);
        return FeTenderHelpConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderHelp> selectPage(int pageNum, int pageSize, FeTenderHelpQuery query) {
        LambdaQueryWrapper<FeTenderHelpPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderHelpPO::getId, FeTenderHelpPO::getCreateTime);
        Page<FeTenderHelpPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderHelpConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderHelp> selectAll() {
        LambdaQueryWrapper<FeTenderHelpPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderHelpPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderHelpPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderHelpConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderHelp entity) {
        FeTenderHelpPO po = FeTenderHelpConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderHelp entity) {
        return mapper.updateById(FeTenderHelpConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FeTenderHelpPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FeTenderHelpPO::getId, ids).eq(FeTenderHelpPO::getDelFlag, NOT_DELETED)
                .set(FeTenderHelpPO::getDelFlag, DELETED)
                .set(FeTenderHelpPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FeTenderHelpPO> buildWrapper(FeTenderHelpQuery query) {
        LambdaQueryWrapper<FeTenderHelpPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderHelpPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                .like(FeTenderHelpPO::getLabel, query.getKeyword()));
        return wrapper;
    }
}
package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvCatalog;
import org.flowengine.reservation.domain.repository.FeRsvCatalogRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvCatalogMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import org.flowengine.reservation.infrastructure.persistence.FeRsvCatalogPO;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvCatalogConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

/**
 * 场景配置包仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同场景仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvCatalogRepositoryImpl implements FeRsvCatalogRepository {

    private final FeRsvCatalogMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeRsvCatalog selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvCatalogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvCatalogPO::getId, id)
                .eq(FeRsvCatalogPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvCatalogConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FeRsvCatalog catalog) {
        FeRsvCatalogPO _po = FeRsvCatalogConverter.toPO(catalog);
        mapper.insert(_po);
        catalog.setId(_po.getId());
        return catalog.getId();
    }

    @Override
    public int update(FeRsvCatalog catalog) {
        return mapper.updateById(FeRsvCatalogConverter.toPO(catalog));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvCatalogPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvCatalogPO::getId, id)
                .eq(FeRsvCatalogPO::getDelFlag, NOT_DELETED)
                .set(FeRsvCatalogPO::getDelFlag, DELETED)
                .set(FeRsvCatalogPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvCatalogConverter.toPO(null), wrapper);
    }

    @Override
    public PageResult<FeRsvCatalog> selectPage(int pageNum, int pageSize, String keyword) {
        LambdaQueryWrapper<FeRsvCatalogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvCatalogPO::getDelFlag, NOT_DELETED)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvCatalogPO::getName, keyword)
                        .or().like(FeRsvCatalogPO::getCode, keyword))
                .orderByDesc(FeRsvCatalogPO::getUpdateTime)
                .orderByAsc(FeRsvCatalogPO::getId);
        Page<FeRsvCatalogPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvCatalogConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }
}

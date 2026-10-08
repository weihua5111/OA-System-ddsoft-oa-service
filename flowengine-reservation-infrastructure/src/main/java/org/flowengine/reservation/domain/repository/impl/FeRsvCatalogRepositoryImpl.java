package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvCatalog;
import org.flowengine.reservation.domain.repository.FeRsvCatalogRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvCatalogMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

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
        LambdaQueryWrapper<FeRsvCatalog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvCatalog::getId, id)
                .eq(FeRsvCatalog::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public Long insert(FeRsvCatalog catalog) {
        mapper.insert(catalog);
        return catalog.getId();
    }

    @Override
    public int update(FeRsvCatalog catalog) {
        return mapper.updateById(catalog);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvCatalog> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvCatalog::getId, id)
                .eq(FeRsvCatalog::getDelFlag, NOT_DELETED)
                .set(FeRsvCatalog::getDelFlag, DELETED)
                .set(FeRsvCatalog::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public IPage<FeRsvCatalog> selectPage(IPage<FeRsvCatalog> page, String keyword) {
        LambdaQueryWrapper<FeRsvCatalog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvCatalog::getDelFlag, NOT_DELETED)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvCatalog::getName, keyword)
                        .or().like(FeRsvCatalog::getCode, keyword))
                .orderByDesc(FeRsvCatalog::getUpdateTime)
                .orderByAsc(FeRsvCatalog::getId);
        return mapper.selectPage(page, wrapper);
    }
}

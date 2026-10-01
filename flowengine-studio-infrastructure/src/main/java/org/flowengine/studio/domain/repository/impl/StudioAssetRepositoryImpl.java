package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.infrastructure.studio.mapper.StudioAssetMapper;
import org.flowengine.studio.domain.model.entity.StudioAsset;
import org.flowengine.studio.domain.repository.StudioAssetRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 素材仓储实现（DDD Infrastructure 层）
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioAssetRepositoryImpl implements StudioAssetRepository {

    private final StudioAssetMapper studioAssetMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public List<StudioAsset> selectListByProject(Long projectId, String assetType) {
        LambdaQueryWrapper<StudioAsset> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioAsset::getProjectId, projectId)
               .eq(StudioAsset::getDelFlag, NOT_DELETED)
               .eq(StringUtils.isNotBlank(assetType), StudioAsset::getAssetType, assetType)
               .orderByDesc(StudioAsset::getCreateTime);
        return studioAssetMapper.selectList(wrapper);
    }

    @Override
    public StudioAsset selectById(Long id) {
        LambdaQueryWrapper<StudioAsset> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioAsset::getId, id).eq(StudioAsset::getDelFlag, NOT_DELETED);
        return studioAssetMapper.selectOne(wrapper);
    }

    @Override
    public int insert(StudioAsset entity) {
        return studioAssetMapper.insert(entity);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioAsset> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioAsset::getId, ids)
               .eq(StudioAsset::getDelFlag, NOT_DELETED)
               .set(StudioAsset::getDelFlag, DELETED)
               .set(StudioAsset::getUpdateTime, LocalDateTime.now());
        int rows = studioAssetMapper.update(null, wrapper);
        log.debug("[StudioAsset] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioAsset> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioAsset::getProjectId, projectId)
               .eq(StudioAsset::getDelFlag, NOT_DELETED)
               .set(StudioAsset::getDelFlag, DELETED)
               .set(StudioAsset::getUpdateTime, LocalDateTime.now());
        int rows = studioAssetMapper.update(null, wrapper);
        log.debug("[StudioAsset] 项目级联逻辑删除 {} 条记录, projectId={}", rows, projectId);
        return rows;
    }
}

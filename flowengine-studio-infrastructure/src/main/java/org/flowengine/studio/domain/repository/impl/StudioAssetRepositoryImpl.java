package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.infrastructure.studio.mapper.StudioAssetMapper;
import org.flowengine.infrastructure.studio.persistence.StudioAssetPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioAssetConverter;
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
        LambdaQueryWrapper<StudioAssetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioAssetPO::getProjectId, projectId)
               .eq(StudioAssetPO::getDelFlag, NOT_DELETED)
               .eq(StringUtils.isNotBlank(assetType), StudioAssetPO::getAssetType, assetType)
               .orderByDesc(StudioAssetPO::getCreateTime);
        return StudioAssetConverter.toDomainList(studioAssetMapper.selectList(wrapper));
    }

    @Override
    public StudioAsset selectById(Long id) {
        LambdaQueryWrapper<StudioAssetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioAssetPO::getId, id).eq(StudioAssetPO::getDelFlag, NOT_DELETED);
        return StudioAssetConverter.toDomain(studioAssetMapper.selectOne(wrapper));
    }

    @Override
    public int insert(StudioAsset entity) {
        StudioAssetPO po = StudioAssetConverter.toPO(entity);
        int rows = studioAssetMapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioAssetPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioAssetPO::getId, ids)
               .eq(StudioAssetPO::getDelFlag, NOT_DELETED)
               .set(StudioAssetPO::getDelFlag, DELETED)
               .set(StudioAssetPO::getUpdateTime, LocalDateTime.now());
        int rows = studioAssetMapper.update(null, wrapper);
        log.debug("[StudioAsset] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioAssetPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioAssetPO::getProjectId, projectId)
               .eq(StudioAssetPO::getDelFlag, NOT_DELETED)
               .set(StudioAssetPO::getDelFlag, DELETED)
               .set(StudioAssetPO::getUpdateTime, LocalDateTime.now());
        int rows = studioAssetMapper.update(null, wrapper);
        log.debug("[StudioAsset] 项目级联逻辑删除 {} 条记录, projectId={}", rows, projectId);
        return rows;
    }
}

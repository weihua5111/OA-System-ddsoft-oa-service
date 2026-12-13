package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.studio.mapper.StudioFolderMapper;
import org.flowengine.infrastructure.studio.persistence.StudioFolderPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioFolderConverter;
import org.flowengine.studio.domain.model.entity.StudioFolder;
import org.flowengine.studio.domain.repository.StudioFolderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 画布文件夹仓储实现
 *
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioFolderRepositoryImpl implements StudioFolderRepository {

    private final StudioFolderMapper studioFolderMapper;

    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public List<StudioFolder> selectListByProject(Long projectId) {
        LambdaQueryWrapper<StudioFolderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioFolderPO::getProjectId, projectId)
                .eq(StudioFolderPO::getDelFlag, NOT_DELETED)
                .orderByAsc(StudioFolderPO::getSortOrder);
        return StudioFolderConverter.toDomainList(studioFolderMapper.selectList(wrapper));
    }

    @Override
    public StudioFolder selectById(Long id) {
        LambdaQueryWrapper<StudioFolderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioFolderPO::getId, id).eq(StudioFolderPO::getDelFlag, NOT_DELETED);
        return StudioFolderConverter.toDomain(studioFolderMapper.selectOne(wrapper));
    }

    @Override
    public int insert(StudioFolder entity) {
        StudioFolderPO po = StudioFolderConverter.toPO(entity);
        int rows = studioFolderMapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(StudioFolder entity) {
        return studioFolderMapper.updateById(StudioFolderConverter.toPO(entity));
    }

    @Override
    public Integer selectMaxSortOrder(Long projectId) {
        LambdaQueryWrapper<StudioFolderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioFolderPO::getSortOrder)
                .eq(StudioFolderPO::getProjectId, projectId)
                .eq(StudioFolderPO::getDelFlag, NOT_DELETED)
                .orderByDesc(StudioFolderPO::getSortOrder)
                .last("LIMIT 1");
        StudioFolder last = StudioFolderConverter.toDomain(studioFolderMapper.selectOne(wrapper));
        return last == null || last.getSortOrder() == null ? null : last.getSortOrder();
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioFolderPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioFolderPO::getId, ids)
                .eq(StudioFolderPO::getDelFlag, NOT_DELETED)
                .set(StudioFolderPO::getDelFlag, DELETED)
                .set(StudioFolderPO::getUpdateTime, LocalDateTime.now());
        int rows = studioFolderMapper.update(null, wrapper);
        log.debug("[StudioFolder] 逻辑删除 {} 条, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioFolderPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioFolderPO::getProjectId, projectId)
                .eq(StudioFolderPO::getDelFlag, NOT_DELETED)
                .set(StudioFolderPO::getDelFlag, DELETED)
                .set(StudioFolderPO::getUpdateTime, LocalDateTime.now());
        int rows = studioFolderMapper.update(null, wrapper);
        log.debug("[StudioFolder] 级联逻辑删除 {} 条文件夹, projectId={}", rows, projectId);
        return rows;
    }
}

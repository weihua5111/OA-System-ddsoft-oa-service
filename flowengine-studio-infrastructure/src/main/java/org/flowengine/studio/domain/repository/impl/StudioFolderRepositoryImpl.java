package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.studio.mapper.StudioFolderMapper;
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
 * @author chenweihua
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
        LambdaQueryWrapper<StudioFolder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioFolder::getProjectId, projectId)
                .eq(StudioFolder::getDelFlag, NOT_DELETED)
                .orderByAsc(StudioFolder::getSortOrder);
        return studioFolderMapper.selectList(wrapper);
    }

    @Override
    public StudioFolder selectById(Long id) {
        LambdaQueryWrapper<StudioFolder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioFolder::getId, id).eq(StudioFolder::getDelFlag, NOT_DELETED);
        return studioFolderMapper.selectOne(wrapper);
    }

    @Override
    public int insert(StudioFolder entity) {
        return studioFolderMapper.insert(entity);
    }

    @Override
    public int updateById(StudioFolder entity) {
        return studioFolderMapper.updateById(entity);
    }

    @Override
    public Integer selectMaxSortOrder(Long projectId) {
        LambdaQueryWrapper<StudioFolder> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioFolder::getSortOrder)
                .eq(StudioFolder::getProjectId, projectId)
                .eq(StudioFolder::getDelFlag, NOT_DELETED)
                .orderByDesc(StudioFolder::getSortOrder)
                .last("LIMIT 1");
        StudioFolder last = studioFolderMapper.selectOne(wrapper);
        return last == null || last.getSortOrder() == null ? null : last.getSortOrder();
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioFolder> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioFolder::getId, ids)
                .eq(StudioFolder::getDelFlag, NOT_DELETED)
                .set(StudioFolder::getDelFlag, DELETED)
                .set(StudioFolder::getUpdateTime, LocalDateTime.now());
        int rows = studioFolderMapper.update(null, wrapper);
        log.debug("[StudioFolder] 逻辑删除 {} 条, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioFolder> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioFolder::getProjectId, projectId)
                .eq(StudioFolder::getDelFlag, NOT_DELETED)
                .set(StudioFolder::getDelFlag, DELETED)
                .set(StudioFolder::getUpdateTime, LocalDateTime.now());
        int rows = studioFolderMapper.update(null, wrapper);
        log.debug("[StudioFolder] 级联逻辑删除 {} 条文件夹, projectId={}", rows, projectId);
        return rows;
    }
}

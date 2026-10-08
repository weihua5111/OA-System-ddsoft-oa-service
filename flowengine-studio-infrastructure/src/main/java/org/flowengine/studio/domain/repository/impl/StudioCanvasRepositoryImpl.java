package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.studio.mapper.StudioCanvasMapper;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
import org.flowengine.studio.domain.repository.StudioCanvasRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 画布仓储实现
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioCanvasRepositoryImpl implements StudioCanvasRepository {

    private final StudioCanvasMapper studioCanvasMapper;

    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public List<StudioCanvas> selectListByProject(Long projectId) {
        LambdaQueryWrapper<StudioCanvas> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioCanvas::getProjectId, projectId)
                .eq(StudioCanvas::getDelFlag, NOT_DELETED)
                .isNull(StudioCanvas::getDeletedAt)
                .orderByAsc(StudioCanvas::getSortOrder);
        return studioCanvasMapper.selectList(wrapper);
    }

    @Override
    public StudioCanvas selectById(Long id) {
        LambdaQueryWrapper<StudioCanvas> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioCanvas::getId, id).eq(StudioCanvas::getDelFlag, NOT_DELETED);
        return studioCanvasMapper.selectOne(wrapper);
    }

    @Override
    public List<StudioCanvas> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        LambdaQueryWrapper<StudioCanvas> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(StudioCanvas::getId, ids).eq(StudioCanvas::getDelFlag, NOT_DELETED);
        return studioCanvasMapper.selectList(wrapper);
    }

    @Override
    public int insert(StudioCanvas entity) {
        return studioCanvasMapper.insert(entity);
    }

    @Override
    public int updateById(StudioCanvas entity) {
        return studioCanvasMapper.updateById(entity);
    }

    @Override
    public int updateWithRevision(StudioCanvas entity) {
        if (entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioCanvas> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioCanvas::getId, entity.getId())
                .eq(StudioCanvas::getRevision, entity.getRevision())
                .eq(StudioCanvas::getDelFlag, NOT_DELETED)
                .isNull(StudioCanvas::getDeletedAt)
                .set(StudioCanvas::getRevision, entity.getRevision() + 1)
                .set(StudioCanvas::getUpdateTime, LocalDateTime.now())
                .set(entity.getUpdateBy() != null, StudioCanvas::getUpdateBy, entity.getUpdateBy())
                .set(entity.getCanvasName() != null, StudioCanvas::getCanvasName, entity.getCanvasName())
                .set(entity.getWidth() != null, StudioCanvas::getWidth, entity.getWidth())
                .set(entity.getHeight() != null, StudioCanvas::getHeight, entity.getHeight())
                .set(entity.getBackground() != null, StudioCanvas::getBackground, entity.getBackground())
                .set(entity.getSortOrder() != null, StudioCanvas::getSortOrder, entity.getSortOrder());
        // folderId 允许显式置空（移回根）；用 Boolean 哨兵区分「未传」与「清 null」
        // 调用方若要改 folder，应走 updateFolderId；此处仅在非 null 时写入，避免误清
        if (entity.getFolderId() != null) {
            wrapper.set(StudioCanvas::getFolderId, entity.getFolderId());
        }
        return studioCanvasMapper.update(null, wrapper);
    }

    @Override
    public int updateSortOrder(Long id, Integer sortOrder) {
        LambdaUpdateWrapper<StudioCanvas> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioCanvas::getId, id)
                .eq(StudioCanvas::getDelFlag, NOT_DELETED)
                .set(StudioCanvas::getSortOrder, sortOrder)
                .set(StudioCanvas::getUpdateTime, LocalDateTime.now());
        return studioCanvasMapper.update(null, wrapper);
    }

    @Override
    public Integer selectMaxSortOrder(Long projectId) {
        LambdaQueryWrapper<StudioCanvas> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioCanvas::getSortOrder)
                .eq(StudioCanvas::getProjectId, projectId)
                .eq(StudioCanvas::getDelFlag, NOT_DELETED)
                .orderByDesc(StudioCanvas::getSortOrder)
                .last("LIMIT 1");
        StudioCanvas last = studioCanvasMapper.selectOne(wrapper);
        return last == null || last.getSortOrder() == null ? null : last.getSortOrder();
    }

    @Override
    public List<StudioCanvas> selectTrashByProject(Long projectId) {
        LambdaQueryWrapper<StudioCanvas> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioCanvas::getProjectId, projectId)
                .eq(StudioCanvas::getDelFlag, NOT_DELETED)
                .isNotNull(StudioCanvas::getDeletedAt)
                .orderByDesc(StudioCanvas::getDeletedAt);
        return studioCanvasMapper.selectList(wrapper);
    }

    @Override
    public Integer selectMaxRevisionByProject(Long projectId) {
        LambdaQueryWrapper<StudioCanvas> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioCanvas::getRevision)
                .eq(StudioCanvas::getProjectId, projectId)
                .eq(StudioCanvas::getDelFlag, NOT_DELETED)
                .isNull(StudioCanvas::getDeletedAt)
                .orderByDesc(StudioCanvas::getRevision)
                .last("LIMIT 1");
        StudioCanvas last = studioCanvasMapper.selectOne(wrapper);
        return last == null || last.getRevision() == null ? null : last.getRevision();
    }

    @Override
    public int countActiveByProject(Long projectId) {
        LambdaQueryWrapper<StudioCanvas> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioCanvas::getProjectId, projectId)
                .eq(StudioCanvas::getDelFlag, NOT_DELETED)
                .isNull(StudioCanvas::getDeletedAt);
        return Math.toIntExact(studioCanvasMapper.selectCount(wrapper));
    }

    @Override
    public int softDeleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioCanvas> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioCanvas::getId, ids)
                .eq(StudioCanvas::getDelFlag, NOT_DELETED)
                .isNull(StudioCanvas::getDeletedAt)
                .set(StudioCanvas::getDeletedAt, LocalDateTime.now())
                .set(StudioCanvas::getUpdateTime, LocalDateTime.now());
        int rows = studioCanvasMapper.update(null, wrapper);
        log.debug("[StudioCanvas] 软删进回收站 {} 条, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int restoreByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioCanvas> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioCanvas::getId, ids)
                .eq(StudioCanvas::getDelFlag, NOT_DELETED)
                .isNotNull(StudioCanvas::getDeletedAt)
                .set(StudioCanvas::getDeletedAt, null)
                .set(StudioCanvas::getUpdateTime, LocalDateTime.now());
        int rows = studioCanvasMapper.update(null, wrapper);
        log.debug("[StudioCanvas] 回收站恢复 {} 条, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int purgeByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioCanvas> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioCanvas::getId, ids)
                .eq(StudioCanvas::getDelFlag, NOT_DELETED)
                .isNotNull(StudioCanvas::getDeletedAt)
                .set(StudioCanvas::getDelFlag, DELETED)
                .set(StudioCanvas::getUpdateTime, LocalDateTime.now());
        int rows = studioCanvasMapper.update(null, wrapper);
        log.debug("[StudioCanvas] 回收站彻底删除 {} 条, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioCanvas> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioCanvas::getProjectId, projectId)
                .eq(StudioCanvas::getDelFlag, NOT_DELETED)
                .set(StudioCanvas::getDelFlag, DELETED)
                .set(StudioCanvas::getUpdateTime, LocalDateTime.now());
        int rows = studioCanvasMapper.update(null, wrapper);
        log.debug("[StudioCanvas] 级联逻辑删除 {} 条画布, projectId={}", rows, projectId);
        return rows;
    }

    @Override
    public int clearFolderId(Long folderId) {
        if (folderId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioCanvas> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioCanvas::getFolderId, folderId)
                .eq(StudioCanvas::getDelFlag, NOT_DELETED)
                .set(StudioCanvas::getFolderId, null)
                .set(StudioCanvas::getUpdateTime, LocalDateTime.now());
        int rows = studioCanvasMapper.update(null, wrapper);
        log.debug("[StudioCanvas] 删夹回根 {} 条, folderId={}", rows, folderId);
        return rows;
    }

    @Override
    public int updateFolderId(Long canvasId, Long folderId) {
        if (canvasId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioCanvas> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioCanvas::getId, canvasId)
                .eq(StudioCanvas::getDelFlag, NOT_DELETED)
                .isNull(StudioCanvas::getDeletedAt)
                .set(StudioCanvas::getFolderId, folderId)
                .set(StudioCanvas::getUpdateTime, LocalDateTime.now());
        return studioCanvasMapper.update(null, wrapper);
    }
}

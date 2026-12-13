package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.studio.mapper.StudioCanvasMapper;
import org.flowengine.infrastructure.studio.persistence.StudioCanvasPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioCanvasConverter;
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
        LambdaQueryWrapper<StudioCanvasPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioCanvasPO::getProjectId, projectId)
                .eq(StudioCanvasPO::getDelFlag, NOT_DELETED)
                .isNull(StudioCanvasPO::getDeletedAt)
                .orderByAsc(StudioCanvasPO::getSortOrder);
        return StudioCanvasConverter.toDomainList(studioCanvasMapper.selectList(wrapper));
    }

    @Override
    public StudioCanvas selectById(Long id) {
        LambdaQueryWrapper<StudioCanvasPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioCanvasPO::getId, id).eq(StudioCanvasPO::getDelFlag, NOT_DELETED);
        return StudioCanvasConverter.toDomain(studioCanvasMapper.selectOne(wrapper));
    }

    @Override
    public List<StudioCanvas> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        LambdaQueryWrapper<StudioCanvasPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(StudioCanvasPO::getId, ids).eq(StudioCanvasPO::getDelFlag, NOT_DELETED);
        return StudioCanvasConverter.toDomainList(studioCanvasMapper.selectList(wrapper));
    }

    @Override
    public int insert(StudioCanvas entity) {
        StudioCanvasPO po = StudioCanvasConverter.toPO(entity);
        int rows = studioCanvasMapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(StudioCanvas entity) {
        return studioCanvasMapper.updateById(StudioCanvasConverter.toPO(entity));
    }

    @Override
    public int updateWithRevision(StudioCanvas entity) {
        if (entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioCanvasPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioCanvasPO::getId, entity.getId())
                .eq(StudioCanvasPO::getRevision, entity.getRevision())
                .eq(StudioCanvasPO::getDelFlag, NOT_DELETED)
                .isNull(StudioCanvasPO::getDeletedAt)
                .set(StudioCanvasPO::getRevision, entity.getRevision() + 1)
                .set(StudioCanvasPO::getUpdateTime, LocalDateTime.now())
                .set(entity.getUpdateBy() != null, StudioCanvasPO::getUpdateBy, entity.getUpdateBy())
                .set(entity.getCanvasName() != null, StudioCanvasPO::getCanvasName, entity.getCanvasName())
                .set(entity.getWidth() != null, StudioCanvasPO::getWidth, entity.getWidth())
                .set(entity.getHeight() != null, StudioCanvasPO::getHeight, entity.getHeight())
                .set(entity.getBackground() != null, StudioCanvasPO::getBackground, entity.getBackground())
                .set(entity.getSortOrder() != null, StudioCanvasPO::getSortOrder, entity.getSortOrder());
        // folderId 允许显式置空（移回根）；用 Boolean 哨兵区分「未传」与「清 null」
        // 调用方若要改 folder，应走 updateFolderId；此处仅在非 null 时写入，避免误清
        if (entity.getFolderId() != null) {
            wrapper.set(StudioCanvasPO::getFolderId, entity.getFolderId());
        }
        return studioCanvasMapper.update(null, wrapper);
    }

    @Override
    public int updateSortOrder(Long id, Integer sortOrder) {
        LambdaUpdateWrapper<StudioCanvasPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioCanvasPO::getId, id)
                .eq(StudioCanvasPO::getDelFlag, NOT_DELETED)
                .set(StudioCanvasPO::getSortOrder, sortOrder)
                .set(StudioCanvasPO::getUpdateTime, LocalDateTime.now());
        return studioCanvasMapper.update(null, wrapper);
    }

    @Override
    public Integer selectMaxSortOrder(Long projectId) {
        LambdaQueryWrapper<StudioCanvasPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioCanvasPO::getSortOrder)
                .eq(StudioCanvasPO::getProjectId, projectId)
                .eq(StudioCanvasPO::getDelFlag, NOT_DELETED)
                .orderByDesc(StudioCanvasPO::getSortOrder)
                .last("LIMIT 1");
        StudioCanvas last = StudioCanvasConverter.toDomain(studioCanvasMapper.selectOne(wrapper));
        return last == null || last.getSortOrder() == null ? null : last.getSortOrder();
    }

    @Override
    public List<StudioCanvas> selectTrashByProject(Long projectId) {
        LambdaQueryWrapper<StudioCanvasPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioCanvasPO::getProjectId, projectId)
                .eq(StudioCanvasPO::getDelFlag, NOT_DELETED)
                .isNotNull(StudioCanvasPO::getDeletedAt)
                .orderByDesc(StudioCanvasPO::getDeletedAt);
        return StudioCanvasConverter.toDomainList(studioCanvasMapper.selectList(wrapper));
    }

    @Override
    public Integer selectMaxRevisionByProject(Long projectId) {
        LambdaQueryWrapper<StudioCanvasPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioCanvasPO::getRevision)
                .eq(StudioCanvasPO::getProjectId, projectId)
                .eq(StudioCanvasPO::getDelFlag, NOT_DELETED)
                .isNull(StudioCanvasPO::getDeletedAt)
                .orderByDesc(StudioCanvasPO::getRevision)
                .last("LIMIT 1");
        StudioCanvas last = StudioCanvasConverter.toDomain(studioCanvasMapper.selectOne(wrapper));
        return last == null || last.getRevision() == null ? null : last.getRevision();
    }

    @Override
    public int countActiveByProject(Long projectId) {
        LambdaQueryWrapper<StudioCanvasPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioCanvasPO::getProjectId, projectId)
                .eq(StudioCanvasPO::getDelFlag, NOT_DELETED)
                .isNull(StudioCanvasPO::getDeletedAt);
        return Math.toIntExact(studioCanvasMapper.selectCount(wrapper));
    }

    @Override
    public int softDeleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioCanvasPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioCanvasPO::getId, ids)
                .eq(StudioCanvasPO::getDelFlag, NOT_DELETED)
                .isNull(StudioCanvasPO::getDeletedAt)
                .set(StudioCanvasPO::getDeletedAt, LocalDateTime.now())
                .set(StudioCanvasPO::getUpdateTime, LocalDateTime.now());
        int rows = studioCanvasMapper.update(null, wrapper);
        log.debug("[StudioCanvas] 软删进回收站 {} 条, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int restoreByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioCanvasPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioCanvasPO::getId, ids)
                .eq(StudioCanvasPO::getDelFlag, NOT_DELETED)
                .isNotNull(StudioCanvasPO::getDeletedAt)
                .set(StudioCanvasPO::getDeletedAt, null)
                .set(StudioCanvasPO::getUpdateTime, LocalDateTime.now());
        int rows = studioCanvasMapper.update(null, wrapper);
        log.debug("[StudioCanvas] 回收站恢复 {} 条, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int purgeByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioCanvasPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioCanvasPO::getId, ids)
                .eq(StudioCanvasPO::getDelFlag, NOT_DELETED)
                .isNotNull(StudioCanvasPO::getDeletedAt)
                .set(StudioCanvasPO::getDelFlag, DELETED)
                .set(StudioCanvasPO::getUpdateTime, LocalDateTime.now());
        int rows = studioCanvasMapper.update(null, wrapper);
        log.debug("[StudioCanvas] 回收站彻底删除 {} 条, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioCanvasPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioCanvasPO::getProjectId, projectId)
                .eq(StudioCanvasPO::getDelFlag, NOT_DELETED)
                .set(StudioCanvasPO::getDelFlag, DELETED)
                .set(StudioCanvasPO::getUpdateTime, LocalDateTime.now());
        int rows = studioCanvasMapper.update(null, wrapper);
        log.debug("[StudioCanvas] 级联逻辑删除 {} 条画布, projectId={}", rows, projectId);
        return rows;
    }

    @Override
    public int clearFolderId(Long folderId) {
        if (folderId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioCanvasPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioCanvasPO::getFolderId, folderId)
                .eq(StudioCanvasPO::getDelFlag, NOT_DELETED)
                .set(StudioCanvasPO::getFolderId, null)
                .set(StudioCanvasPO::getUpdateTime, LocalDateTime.now());
        int rows = studioCanvasMapper.update(null, wrapper);
        log.debug("[StudioCanvas] 删夹回根 {} 条, folderId={}", rows, folderId);
        return rows;
    }

    @Override
    public int updateFolderId(Long canvasId, Long folderId) {
        if (canvasId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioCanvasPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioCanvasPO::getId, canvasId)
                .eq(StudioCanvasPO::getDelFlag, NOT_DELETED)
                .isNull(StudioCanvasPO::getDeletedAt)
                .set(StudioCanvasPO::getFolderId, folderId)
                .set(StudioCanvasPO::getUpdateTime, LocalDateTime.now());
        return studioCanvasMapper.update(null, wrapper);
    }
}

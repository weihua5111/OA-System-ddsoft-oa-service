package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.studio.mapper.StudioPageMapper;
import org.flowengine.infrastructure.studio.persistence.StudioPagePO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioPageConverter;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * Studio 页面仓储实现（DDD Infrastructure 层）
 *
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioPageRepositoryImpl implements StudioPageRepository {

    private final StudioPageMapper studioPageMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    /**
     * 列表刻意不查 content 字段。
     * content 单页可达数 MB，若随列表返回，打开一个有 20 页的项目会瞬间传输几十 MB，
     * 列表接口会退化成慢接口。编辑器只在真正打开某一页时才请求 content。
     */
    @Override
    public List<StudioPage> selectListByProject(Long projectId) {
        LambdaQueryWrapper<StudioPagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioPagePO::getId, StudioPagePO::getProjectId, StudioPagePO::getCanvasId,
                StudioPagePO::getPageName,
                StudioPagePO::getSortOrder, StudioPagePO::getWidth, StudioPagePO::getHeight,
                StudioPagePO::getBackground, StudioPagePO::getRevision,
                StudioPagePO::getDeletedAt,
                StudioPagePO::getCreateBy, StudioPagePO::getCreateTime,
                StudioPagePO::getUpdateBy, StudioPagePO::getUpdateTime);
        wrapper.eq(StudioPagePO::getProjectId, projectId)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED)
               .isNull(StudioPagePO::getDeletedAt)
               .orderByAsc(StudioPagePO::getSortOrder);
        return StudioPageConverter.toDomainList(studioPageMapper.selectList(wrapper));
    }

    /**
     * 预览包：含 content。编辑器列表仍走无 content 的 selectListByProject。
     * T29-02）
     */
    @Override
    public List<StudioPage> selectListWithContentByProject(Long projectId) {
        LambdaQueryWrapper<StudioPagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioPagePO::getProjectId, projectId)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED)
               .isNull(StudioPagePO::getDeletedAt)
               .orderByAsc(StudioPagePO::getSortOrder);
        return StudioPageConverter.toDomainList(studioPageMapper.selectList(wrapper));
    }

    @Override
    public List<StudioPage> selectTrashByProject(Long projectId) {
        LambdaQueryWrapper<StudioPagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioPagePO::getId, StudioPagePO::getProjectId, StudioPagePO::getCanvasId,
                StudioPagePO::getPageName,
                StudioPagePO::getSortOrder, StudioPagePO::getWidth, StudioPagePO::getHeight,
                StudioPagePO::getBackground, StudioPagePO::getRevision,
                StudioPagePO::getDeletedAt,
                StudioPagePO::getCreateBy, StudioPagePO::getCreateTime,
                StudioPagePO::getUpdateBy, StudioPagePO::getUpdateTime);
        wrapper.eq(StudioPagePO::getProjectId, projectId)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED)
               .isNotNull(StudioPagePO::getDeletedAt)
               .orderByDesc(StudioPagePO::getDeletedAt);
        return StudioPageConverter.toDomainList(studioPageMapper.selectList(wrapper));
    }

    @Override
    public int countActiveByCanvas(Long canvasId) {
        if (canvasId == null) {
            return 0;
        }
        LambdaQueryWrapper<StudioPagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioPagePO::getCanvasId, canvasId)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED)
               .isNull(StudioPagePO::getDeletedAt);
        return Math.toIntExact(studioPageMapper.selectCount(wrapper));
    }

    @Override
    public StudioPage selectById(Long id) {
        LambdaQueryWrapper<StudioPagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioPagePO::getId, id).eq(StudioPagePO::getDelFlag, NOT_DELETED);
        return StudioPageConverter.toDomain(studioPageMapper.selectOne(wrapper));
    }

    @Override
    public int insert(StudioPage entity) {
        StudioPagePO po = StudioPageConverter.toPO(entity);
        int rows = studioPageMapper.insert(po);
        // 主键由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(StudioPage entity) {
        return studioPageMapper.updateById(StudioPageConverter.toPO(entity));
    }

    /**
     * 编辑器保存内容走这条路径。
     * 编辑器是长会话场景（用户可能开着页面几小时），两个标签页同时编辑同一页面时，
     * 无版本校验的覆盖会直接吞掉另一个会话的改动，因此这里必须做乐观锁。
     */
    @Override
    public int updateWithRevision(StudioPage entity) {
        if (entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioPagePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioPagePO::getId, entity.getId())
               .eq(StudioPagePO::getRevision, entity.getRevision())
               .eq(StudioPagePO::getDelFlag, NOT_DELETED)
               .isNull(StudioPagePO::getDeletedAt)
               .set(StudioPagePO::getRevision, entity.getRevision() + 1)
               .set(StudioPagePO::getUpdateTime, LocalDateTime.now())
               .set(entity.getUpdateBy() != null, StudioPagePO::getUpdateBy, entity.getUpdateBy())
               .set(entity.getPageName() != null, StudioPagePO::getPageName, entity.getPageName())
               .set(entity.getWidth() != null, StudioPagePO::getWidth, entity.getWidth())
               .set(entity.getHeight() != null, StudioPagePO::getHeight, entity.getHeight())
               .set(entity.getBackground() != null, StudioPagePO::getBackground, entity.getBackground())
               .set(entity.getContent() != null, StudioPagePO::getContent, entity.getContent());
        return studioPageMapper.update(null, wrapper);
    }

    @Override
    public int updateSortOrder(Long id, Integer sortOrder) {
        LambdaUpdateWrapper<StudioPagePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioPagePO::getId, id)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED)
               .isNull(StudioPagePO::getDeletedAt)
               .set(StudioPagePO::getSortOrder, sortOrder)
               .set(StudioPagePO::getUpdateTime, LocalDateTime.now());
        return studioPageMapper.update(null, wrapper);
    }

    @Override
    public Integer selectMaxSortOrder(Long projectId) {
        LambdaQueryWrapper<StudioPagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioPagePO::getSortOrder)
               .eq(StudioPagePO::getProjectId, projectId)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED)
               .isNull(StudioPagePO::getDeletedAt)
               .orderByDesc(StudioPagePO::getSortOrder)
               .last("LIMIT 1");
        StudioPage last = StudioPageConverter.toDomain(studioPageMapper.selectOne(wrapper));
        return last == null || last.getSortOrder() == null ? null : last.getSortOrder();
    }

    @Override
    public Integer selectMaxRevisionByProject(Long projectId) {
        LambdaQueryWrapper<StudioPagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioPagePO::getRevision)
               .eq(StudioPagePO::getProjectId, projectId)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED)
               .isNull(StudioPagePO::getDeletedAt)
               .orderByDesc(StudioPagePO::getRevision)
               .last("LIMIT 1");
        StudioPage last = StudioPageConverter.toDomain(studioPageMapper.selectOne(wrapper));
        return last == null || last.getRevision() == null ? null : last.getRevision();
    }

    @Override
    public int softDeleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioPagePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioPagePO::getId, ids)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED)
               .isNull(StudioPagePO::getDeletedAt)
               .set(StudioPagePO::getDeletedAt, LocalDateTime.now())
               .set(StudioPagePO::getUpdateTime, LocalDateTime.now());
        int rows = studioPageMapper.update(null, wrapper);
        log.debug("[StudioPage] 软删进回收站 {} 条, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int restoreByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioPagePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioPagePO::getId, ids)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED)
               .isNotNull(StudioPagePO::getDeletedAt)
               .set(StudioPagePO::getDeletedAt, null)
               .set(StudioPagePO::getUpdateTime, LocalDateTime.now());
        int rows = studioPageMapper.update(null, wrapper);
        log.debug("[StudioPage] 回收站恢复 {} 条, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int purgeByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioPagePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioPagePO::getId, ids)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED)
               .isNotNull(StudioPagePO::getDeletedAt)
               .set(StudioPagePO::getDelFlag, DELETED)
               .set(StudioPagePO::getUpdateTime, LocalDateTime.now());
        int rows = studioPageMapper.update(null, wrapper);
        log.debug("[StudioPage] 回收站彻底删除 {} 条, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioPagePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioPagePO::getId, ids)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED)
               .set(StudioPagePO::getDelFlag, DELETED)
               .set(StudioPagePO::getUpdateTime, LocalDateTime.now());
        int rows = studioPageMapper.update(null, wrapper);
        log.debug("[StudioPage] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioPagePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioPagePO::getProjectId, projectId)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED)
               .set(StudioPagePO::getDelFlag, DELETED)
               .set(StudioPagePO::getUpdateTime, LocalDateTime.now());
        int rows = studioPageMapper.update(null, wrapper);
        log.debug("[StudioPage] 级联逻辑删除 {} 条页面, projectId={}", rows, projectId);
        return rows;
    }

    @Override
    public long countByProject(Long projectId) {
        // 徽章 badge_pages 语义，查询条件与原 StudioBadgeDatasetApplicationService 内联版逐字一致
        return studioPageMapper.selectCount(new LambdaQueryWrapper<StudioPagePO>()
                .eq(StudioPagePO::getProjectId, projectId)
                .eq(StudioPagePO::getDelFlag, NOT_DELETED));
    }

    @Override
    public List<StudioPage> selectBatchByIds(Collection<Long> ids) {
        return StudioPageConverter.toDomainList(studioPageMapper.selectBatchIds(ids));
    }
}

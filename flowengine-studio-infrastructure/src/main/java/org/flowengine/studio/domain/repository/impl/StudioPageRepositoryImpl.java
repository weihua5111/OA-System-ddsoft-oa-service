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
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

    /**
     * 只读 content 一列。
     * <p>
     * 列表接口要按需带回「首页 content」：只取第一页的大字段，
     * 不必把整行（含 create_by/update_by 等）再读一遍。
     */
    @Override
    public String selectContentById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<StudioPagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioPagePO::getContent)
               .eq(StudioPagePO::getId, id)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED);
        StudioPagePO po = studioPageMapper.selectOne(wrapper);
        return po == null ? null : po.getContent();
    }

    /**
     * 批量读轻量列（不含 content）。
     * <p>
     * 批量删除要逐页判断「在不在回收站」「挂在哪张画布」，原先用 selectById 逐条读，
     * 每页都把整份 content 读回来再丢掉。这里一次查询只取判定需要的几列。
     */
    @Override
    public List<StudioPage> selectLiteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<StudioPagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioPagePO::getId, StudioPagePO::getProjectId, StudioPagePO::getCanvasId,
                StudioPagePO::getDeletedAt, StudioPagePO::getDelFlag)
               .in(StudioPagePO::getId, ids)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED);
        return StudioPageConverter.toDomainList(studioPageMapper.selectList(wrapper));
    }

    /**
     * 批量取 id → project_id（列裁剪）。
     * <p>
     * 批量删除 / 恢复 / 排序这类入口只需要知道「每页属于哪个项目」，
     * 原来的逐条 selectById 会把 content 一起读回来，代价完全没必要。
     */
    @Override
    public Map<Long, Long> selectProjectIdsByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        LambdaQueryWrapper<StudioPagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioPagePO::getId, StudioPagePO::getProjectId)
               .in(StudioPagePO::getId, ids)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED);
        List<StudioPagePO> rows = studioPageMapper.selectList(wrapper);
        Map<Long, Long> out = new HashMap<>(rows.size());
        for (StudioPagePO row : rows) {
            if (row.getId() != null && row.getProjectId() != null) {
                out.put(row.getId(), row.getProjectId());
            }
        }
        return out;
    }

    /**
     * 批量判存在，只查 id。
     * <p>
     * 协作压实原先把整页 content 全读回来只为了判存在，26 页项目每 5 秒白读一遍全量内容。
     * 判定口径与 selectBatchByIds 一致：不过滤 del_flag / deleted_at，只问「这行在不在」。
     */
    @Override
    public Set<Long> selectExistingIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Set.of();
        }
        LambdaQueryWrapper<StudioPagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioPagePO::getId).in(StudioPagePO::getId, ids);
        List<StudioPagePO> rows = studioPageMapper.selectList(wrapper);
        Set<Long> out = new HashSet<>(rows.size());
        for (StudioPagePO row : rows) {
            if (row.getId() != null) {
                out.add(row.getId());
            }
        }
        return out;
    }

    /**
     * 批量更新排序序号。
     * <p>
     * 排序保存在事务内逐条 update，页数多时往返次数与页数成正比。
     * 这里构造只带 id / sort_order / update_time 的 PO，交给 MP 的批处理通道，
     * 逐行语义（按 id 更新、仅活跃页生效）与 {@link #updateSortOrder} 保持一致。
     */
    @Override
    public int updateSortOrders(Map<Long, Integer> sortOrders) {
        if (sortOrders == null || sortOrders.isEmpty()) {
            return 0;
        }
        LocalDateTime now = LocalDateTime.now();
        List<StudioPagePO> rows = new ArrayList<>(sortOrders.size());
        for (Map.Entry<Long, Integer> entry : sortOrders.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            rows.add(new StudioPagePO()
                    .setId(entry.getKey())
                    .setSortOrder(entry.getValue())
                    .setUpdateTime(now));
        }
        if (rows.isEmpty()) {
            return 0;
        }
        boolean ok = studioPageMapper.updateBatchById(rows);
        return ok ? rows.size() : 0;
    }

    /**
     * 批量更新（含 content），协作压实写脏页用。
     * <p>
     * 逐页 updateById 会让一次压实产生 N 次往返；这里走 MP 批处理，只在 po 里带上
     * 幂等可覆盖的列（content / page_name / update_time），未设置的列不会被 SET。
     */
    @Override
    public int updateBatchById(Collection<StudioPage> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<StudioPagePO> rows = new ArrayList<>(entities.size());
        for (StudioPage entity : entities) {
            if (entity == null || entity.getId() == null) {
                continue;
            }
            rows.add(StudioPageConverter.toPO(entity));
        }
        if (rows.isEmpty()) {
            return 0;
        }
        boolean ok = studioPageMapper.updateBatchById(rows);
        return ok ? rows.size() : 0;
    }
}

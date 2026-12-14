package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.toolkit.SqlHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.studio.mapper.StudioEventMapper;
import org.flowengine.infrastructure.studio.persistence.StudioEventPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioEventConverter;
import org.flowengine.studio.domain.model.entity.StudioEvent;
import org.flowengine.studio.domain.repository.StudioEventRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Studio 事件仓储实现
 *
 *
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioEventRepositoryImpl implements StudioEventRepository {

    private final StudioEventMapper studioEventMapper;

    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";
    /** 每次批处理提交的行数；事件一行只有几百字节，200 条一批足够且不至于让单批 SQL 过长 */
    private static final int BATCH_SIZE = 200;
    /**
     * 批处理入口（{@code SqlHelper.executeBatch}）要的是 MyBatis 自己的 Log，
     * 而不是 Lombok 的 slf4j Logger —— 两者类型不同，不能混用。
     */
    private static final org.apache.ibatis.logging.Log BATCH_LOG =
            org.apache.ibatis.logging.LogFactory.getLog(StudioEventRepositoryImpl.class);

    @Override
    public List<StudioEvent> selectByPageId(Long pageId) {
        LambdaQueryWrapper<StudioEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioEventPO::getPageId, pageId)
               .eq(StudioEventPO::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioEventPO::getSortNo)
               .orderByAsc(StudioEventPO::getId);
        return StudioEventConverter.toDomainList(studioEventMapper.selectList(wrapper));
    }

    /**
     * 项目级批量读。
     * <p>
     * 走 idx_studio_event_project(project_id, del_flag)，一次带回项目内全部事件；
     * 排序按 page_id 分组（组内仍按 sort_no / id），调用方直接顺序分组即可，
     * 不必在内存里再排一遍。
     */
    @Override
    public List<StudioEvent> selectByProjectId(Long projectId) {
        if (projectId == null) {
            return List.of();
        }
        LambdaQueryWrapper<StudioEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioEventPO::getProjectId, projectId)
               .eq(StudioEventPO::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioEventPO::getPageId)
               .orderByAsc(StudioEventPO::getSortNo)
               .orderByAsc(StudioEventPO::getId);
        return StudioEventConverter.toDomainList(studioEventMapper.selectList(wrapper));
    }

    @Override
    public List<StudioEvent> selectByPageAndNode(Long pageId, String nodeId) {
        String nid = nodeId == null ? "" : nodeId;
        LambdaQueryWrapper<StudioEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioEventPO::getPageId, pageId)
               .eq(StudioEventPO::getNodeId, nid)
               .eq(StudioEventPO::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioEventPO::getSortNo)
               .orderByAsc(StudioEventPO::getId);
        return StudioEventConverter.toDomainList(studioEventMapper.selectList(wrapper));
    }

    @Override
    public StudioEvent selectById(Long id) {
        LambdaQueryWrapper<StudioEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioEventPO::getId, id).eq(StudioEventPO::getDelFlag, NOT_DELETED);
        return StudioEventConverter.toDomain(studioEventMapper.selectOne(wrapper));
    }

    @Override
    public List<StudioEvent> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<StudioEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(StudioEventPO::getId, ids).eq(StudioEventPO::getDelFlag, NOT_DELETED);
        return StudioEventConverter.toDomainList(studioEventMapper.selectList(wrapper));
    }

    @Override
    public int insert(StudioEvent entity) {
        StudioEventPO po = StudioEventConverter.toPO(entity);
        int rows = studioEventMapper.insert(po);
        // 主键由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    /**
     * 批量插入并回写各自的主键。
     * <p>
     * 雪花 ID 由 MP 在 insert 前就赋到 PO 上，批处理结束后按原顺序回写域实体，
     * 调用方才能把「临时 ID → 真实 ID」的映射回给前端。
     */
    @Override
    public int insertBatch(List<StudioEvent> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<StudioEventPO> rows = new ArrayList<>(entities.size());
        for (StudioEvent entity : entities) {
            rows.add(StudioEventConverter.toPO(entity));
        }
        boolean ok = studioEventMapper.insertBatch(rows, BATCH_SIZE);
        if (!ok) {
            return 0;
        }
        for (int i = 0; i < entities.size(); i++) {
            entities.get(i).setId(rows.get(i).getId());
        }
        return entities.size();
    }

    /**
     * 与页面保存同口径的乐观锁。
     * 协作下两会话改同一事件时，后写者必须收到冲突而不是静默覆盖动作链。
     */
    @Override
    public int updateWithRevision(StudioEvent entity) {
        if (entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        return studioEventMapper.update(null, revisionWrapper(StudioEventConverter.toPO(entity)));
    }

    /**
     * 批量乐观锁更新。
     * <p>
     * WHERE 条件与逐条版本完全一致（id + revision + del_flag），只是改成一次 JDBC 批处理，
     * 一次保存多个事件不再产生 N 次往返。
     * <p>
     * 批处理拿不到逐语句影响行数，因此在同一事务内回读 revision 来判定「谁真的被推进了」：
     * 有并发写过时 WHERE revision 不匹配 → 该行不会推进 → 计数对不上 → 调用方报冲突。
     * 这与逐条 update 的 rows==0 判定等价，不会把并发覆盖静默吞掉。
     */
    @Override
    public int updateBatchWithRevision(List<StudioEvent> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<StudioEventPO> rows = new ArrayList<>(entities.size());
        Map<Long, Integer> expected = new HashMap<>(entities.size());
        List<Long> ids = new ArrayList<>(entities.size());
        for (StudioEvent entity : entities) {
            if (entity == null || entity.getId() == null || entity.getRevision() == null) {
                continue;
            }
            rows.add(StudioEventConverter.toPO(entity));
            expected.put(entity.getId(), entity.getRevision() + 1);
            ids.add(entity.getId());
        }
        if (rows.isEmpty()) {
            return 0;
        }
        SqlHelper.executeBatch(StudioEventPO.class, BATCH_LOG, rows, BATCH_SIZE,
                (sqlSession, po) -> sqlSession.getMapper(StudioEventMapper.class)
                        .update(null, revisionWrapper(po)));
        int advanced = 0;
        for (StudioEvent after : selectByIds(ids)) {
            Integer want = expected.get(after.getId());
            if (want != null && want.equals(after.getRevision())) {
                advanced += 1;
            }
        }
        return advanced;
    }

    /**
     * 逐条与批量共用的乐观锁 SET / WHERE。
     * <p>
     * 只覆盖调用方显式传入的字段（null = 保持数据库原值），与改造前逐字一致。
     */
    private static LambdaUpdateWrapper<StudioEventPO> revisionWrapper(StudioEventPO po) {
        int baseRevision = po.getRevision() == null ? 0 : po.getRevision();
        LambdaUpdateWrapper<StudioEventPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioEventPO::getId, po.getId())
               .eq(StudioEventPO::getRevision, baseRevision)
               .eq(StudioEventPO::getDelFlag, NOT_DELETED)
               .set(StudioEventPO::getRevision, baseRevision + 1)
               .set(StudioEventPO::getUpdateTime, LocalDateTime.now())
               .set(po.getUpdateBy() != null, StudioEventPO::getUpdateBy, po.getUpdateBy())
               .set(po.getNodeId() != null, StudioEventPO::getNodeId, po.getNodeId())
               .set(po.getScope() != null, StudioEventPO::getScope, po.getScope())
               .set(po.getTrigger() != null, StudioEventPO::getTrigger, po.getTrigger())
               .set(po.getTriggerParam() != null, StudioEventPO::getTriggerParam, po.getTriggerParam())
               .set(po.getActions() != null, StudioEventPO::getActions, po.getActions())
               .set(po.getSortNo() != null, StudioEventPO::getSortNo, po.getSortNo())
               .set(po.getEnabled() != null, StudioEventPO::getEnabled, po.getEnabled());
        return wrapper;
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioEventPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioEventPO::getId, ids)
               .eq(StudioEventPO::getDelFlag, NOT_DELETED)
               .set(StudioEventPO::getDelFlag, DELETED)
               .set(StudioEventPO::getUpdateTime, LocalDateTime.now());
        int rows = studioEventMapper.update(null, wrapper);
        log.debug("[StudioEvent] 逻辑删除 {} 条, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByPageIds(List<Long> pageIds) {
        if (pageIds == null || pageIds.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioEventPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioEventPO::getPageId, pageIds)
               .eq(StudioEventPO::getDelFlag, NOT_DELETED)
               .set(StudioEventPO::getDelFlag, DELETED)
               .set(StudioEventPO::getUpdateTime, LocalDateTime.now());
        int rows = studioEventMapper.update(null, wrapper);
        log.debug("[StudioEvent] 按页级联软删 {} 条, pageIds={}", rows, pageIds);
        return rows;
    }

    @Override
    public int restoreByPageIds(List<Long> pageIds) {
        if (pageIds == null || pageIds.isEmpty()) {
            return 0;
        }
        // 与页恢复配套：把该页已软删事件一并恢复。进站前用户自删的也会回来，可接受。
        LambdaUpdateWrapper<StudioEventPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioEventPO::getPageId, pageIds)
               .eq(StudioEventPO::getDelFlag, DELETED)
               .set(StudioEventPO::getDelFlag, NOT_DELETED)
               .set(StudioEventPO::getUpdateTime, LocalDateTime.now());
        int rows = studioEventMapper.update(null, wrapper);
        log.debug("[StudioEvent] 按页恢复 {} 条, pageIds={}", rows, pageIds);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioEventPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioEventPO::getProjectId, projectId)
               .eq(StudioEventPO::getDelFlag, NOT_DELETED)
               .set(StudioEventPO::getDelFlag, DELETED)
               .set(StudioEventPO::getUpdateTime, LocalDateTime.now());
        return studioEventMapper.update(null, wrapper);
    }
}

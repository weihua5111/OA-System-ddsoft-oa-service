package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.toolkit.SqlHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.studio.mapper.StudioVariableMapper;
import org.flowengine.infrastructure.studio.persistence.StudioVariablePO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioVariableConverter;
import org.flowengine.studio.domain.model.entity.StudioVariable;
import org.flowengine.studio.domain.repository.StudioVariableRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Studio 变量仓储实现
 *
 *
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioVariableRepositoryImpl implements StudioVariableRepository {

    private final StudioVariableMapper studioVariableMapper;

    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";
    private static final String SCOPE_GLOBAL = "global";
    private static final String SCOPE_PAGE = "page";
    /** 每次批处理提交的行数 */
    private static final int BATCH_SIZE = 200;
    /** 批处理入口要的是 MyBatis 自己的 Log，不是 Lombok 的 slf4j Logger */
    private static final org.apache.ibatis.logging.Log BATCH_LOG =
            org.apache.ibatis.logging.LogFactory.getLog(StudioVariableRepositoryImpl.class);

    @Override
    public List<StudioVariable> selectGlobalByProject(Long projectId) {
        LambdaQueryWrapper<StudioVariablePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioVariablePO::getProjectId, projectId)
               .eq(StudioVariablePO::getScope, SCOPE_GLOBAL)
               .eq(StudioVariablePO::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioVariablePO::getSortNo)
               .orderByAsc(StudioVariablePO::getId);
        return StudioVariableConverter.toDomainList(studioVariableMapper.selectList(wrapper));
    }

    @Override
    public List<StudioVariable> selectByPageId(Long pageId) {
        LambdaQueryWrapper<StudioVariablePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioVariablePO::getPageId, pageId)
               .eq(StudioVariablePO::getScope, SCOPE_PAGE)
               .eq(StudioVariablePO::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioVariablePO::getSortNo)
               .orderByAsc(StudioVariablePO::getId);
        return StudioVariableConverter.toDomainList(studioVariableMapper.selectList(wrapper));
    }

    /**
     * 项目级页面变量批量读。
     * <p>
     * 走 idx_studio_variable_scope(project_id, scope, page_id, del_flag)，一次带回全部页面变量；
     * 排序按 page_id 分组（组内按 sort_no / id），调用方顺序分组即可。
     */
    @Override
    public List<StudioVariable> selectPageScopedByProject(Long projectId) {
        if (projectId == null) {
            return List.of();
        }
        LambdaQueryWrapper<StudioVariablePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioVariablePO::getProjectId, projectId)
               .eq(StudioVariablePO::getScope, SCOPE_PAGE)
               .eq(StudioVariablePO::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioVariablePO::getPageId)
               .orderByAsc(StudioVariablePO::getSortNo)
               .orderByAsc(StudioVariablePO::getId);
        return StudioVariableConverter.toDomainList(studioVariableMapper.selectList(wrapper));
    }

    @Override
    public StudioVariable selectById(Long id) {
        LambdaQueryWrapper<StudioVariablePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioVariablePO::getId, id).eq(StudioVariablePO::getDelFlag, NOT_DELETED);
        return StudioVariableConverter.toDomain(studioVariableMapper.selectOne(wrapper));
    }

    @Override
    public List<StudioVariable> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<StudioVariablePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(StudioVariablePO::getId, ids).eq(StudioVariablePO::getDelFlag, NOT_DELETED);
        return StudioVariableConverter.toDomainList(studioVariableMapper.selectList(wrapper));
    }

    @Override
    public int insert(StudioVariable entity) {
        StudioVariablePO po = StudioVariableConverter.toPO(entity);
        int rows = studioVariableMapper.insert(po);
        // 主键由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int insertBatch(List<StudioVariable> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<StudioVariablePO> rows = new ArrayList<>(entities.size());
        for (StudioVariable entity : entities) {
            rows.add(StudioVariableConverter.toPO(entity));
        }
        boolean ok = studioVariableMapper.insertBatch(rows, BATCH_SIZE);
        if (!ok) {
            return 0;
        }
        // 雪花 ID 在批处理前已赋到 PO 上，按原顺序回写域实体，调用方才能把 tempId → 真实 ID 回给前端
        for (int i = 0; i < entities.size(); i++) {
            entities.get(i).setId(rows.get(i).getId());
        }
        return entities.size();
    }

    @Override
    public int updateWithRevision(StudioVariable entity) {
        if (entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        return studioVariableMapper.update(null, revisionWrapper(StudioVariableConverter.toPO(entity)));
    }

    /**
     * 批量乐观锁更新。
     * <p>
     * WHERE / SET 与逐条 {@link #updateWithRevision} 完全一致（id + revision + del_flag），
     * 只是改成一次 JDBC 批处理。批处理拿不到逐语句影响行数，故在同一事务内回读 revision：
     * 只有真正被推进到 revision+1 的行才计数，计数小于入参条数即说明存在冲突。
     */
    @Override
    public int updateBatchWithRevision(List<StudioVariable> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<StudioVariablePO> rows = new ArrayList<>(entities.size());
        Map<Long, Integer> expected = new HashMap<>(entities.size());
        List<Long> ids = new ArrayList<>(entities.size());
        for (StudioVariable entity : entities) {
            if (entity == null || entity.getId() == null || entity.getRevision() == null) {
                continue;
            }
            rows.add(StudioVariableConverter.toPO(entity));
            expected.put(entity.getId(), entity.getRevision() + 1);
            ids.add(entity.getId());
        }
        if (rows.isEmpty()) {
            return 0;
        }
        SqlHelper.executeBatch(StudioVariablePO.class, BATCH_LOG, rows, BATCH_SIZE,
                (sqlSession, po) -> sqlSession.getMapper(StudioVariableMapper.class)
                        .update(null, revisionWrapper(po)));
        int advanced = 0;
        for (StudioVariable after : selectByIds(ids)) {
            Integer want = expected.get(after.getId());
            if (want != null && want.equals(after.getRevision())) {
                advanced += 1;
            }
        }
        return advanced;
    }

    /** 逐条与批量共用的乐观锁 SET / WHERE；null 字段不覆盖数据库原值。 */
    private static LambdaUpdateWrapper<StudioVariablePO> revisionWrapper(StudioVariablePO po) {
        int baseRevision = po.getRevision() == null ? 0 : po.getRevision();
        LambdaUpdateWrapper<StudioVariablePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioVariablePO::getId, po.getId())
               .eq(StudioVariablePO::getRevision, baseRevision)
               .eq(StudioVariablePO::getDelFlag, NOT_DELETED)
               .set(StudioVariablePO::getRevision, baseRevision + 1)
               .set(StudioVariablePO::getUpdateTime, LocalDateTime.now())
               .set(po.getUpdateBy() != null, StudioVariablePO::getUpdateBy, po.getUpdateBy())
               .set(po.getName() != null, StudioVariablePO::getName, po.getName())
               .set(po.getValue() != null, StudioVariablePO::getValue, po.getValue())
               .set(po.getValueType() != null, StudioVariablePO::getValueType, po.getValueType())
               .set(po.getSortNo() != null, StudioVariablePO::getSortNo, po.getSortNo());
        return wrapper;
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioVariablePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioVariablePO::getId, ids)
               .eq(StudioVariablePO::getDelFlag, NOT_DELETED)
               .set(StudioVariablePO::getDelFlag, DELETED)
               .set(StudioVariablePO::getUpdateTime, LocalDateTime.now());
        int rows = studioVariableMapper.update(null, wrapper);
        log.debug("[StudioVariable] 逻辑删除 {} 条, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByPageIds(List<Long> pageIds) {
        if (pageIds == null || pageIds.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioVariablePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioVariablePO::getPageId, pageIds)
               .eq(StudioVariablePO::getScope, SCOPE_PAGE)
               .eq(StudioVariablePO::getDelFlag, NOT_DELETED)
               .set(StudioVariablePO::getDelFlag, DELETED)
               .set(StudioVariablePO::getUpdateTime, LocalDateTime.now());
        int rows = studioVariableMapper.update(null, wrapper);
        log.debug("[StudioVariable] 按页级联软删 {} 条, pageIds={}", rows, pageIds);
        return rows;
    }

    @Override
    public int restoreByPageIds(List<Long> pageIds) {
        if (pageIds == null || pageIds.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioVariablePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioVariablePO::getPageId, pageIds)
               .eq(StudioVariablePO::getScope, SCOPE_PAGE)
               .eq(StudioVariablePO::getDelFlag, DELETED)
               .set(StudioVariablePO::getDelFlag, NOT_DELETED)
               .set(StudioVariablePO::getUpdateTime, LocalDateTime.now());
        int rows = studioVariableMapper.update(null, wrapper);
        log.debug("[StudioVariable] 按页恢复 {} 条, pageIds={}", rows, pageIds);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioVariablePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioVariablePO::getProjectId, projectId)
               .eq(StudioVariablePO::getDelFlag, NOT_DELETED)
               .set(StudioVariablePO::getDelFlag, DELETED)
               .set(StudioVariablePO::getUpdateTime, LocalDateTime.now());
        return studioVariableMapper.update(null, wrapper);
    }
}

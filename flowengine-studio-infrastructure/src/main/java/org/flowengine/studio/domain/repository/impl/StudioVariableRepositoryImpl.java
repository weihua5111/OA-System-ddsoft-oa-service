package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.studio.mapper.StudioVariableMapper;
import org.flowengine.studio.domain.model.entity.StudioVariable;
import org.flowengine.studio.domain.repository.StudioVariableRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 变量仓储实现
 *
 * 20260923-chenweihua
 *
 * @author chenweihua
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

    @Override
    public List<StudioVariable> selectGlobalByProject(Long projectId) {
        LambdaQueryWrapper<StudioVariable> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioVariable::getProjectId, projectId)
               .eq(StudioVariable::getScope, SCOPE_GLOBAL)
               .eq(StudioVariable::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioVariable::getSortNo)
               .orderByAsc(StudioVariable::getId);
        return studioVariableMapper.selectList(wrapper);
    }

    @Override
    public List<StudioVariable> selectByPageId(Long pageId) {
        LambdaQueryWrapper<StudioVariable> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioVariable::getPageId, pageId)
               .eq(StudioVariable::getScope, SCOPE_PAGE)
               .eq(StudioVariable::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioVariable::getSortNo)
               .orderByAsc(StudioVariable::getId);
        return studioVariableMapper.selectList(wrapper);
    }

    @Override
    public StudioVariable selectById(Long id) {
        LambdaQueryWrapper<StudioVariable> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioVariable::getId, id).eq(StudioVariable::getDelFlag, NOT_DELETED);
        return studioVariableMapper.selectOne(wrapper);
    }

    @Override
    public List<StudioVariable> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<StudioVariable> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(StudioVariable::getId, ids).eq(StudioVariable::getDelFlag, NOT_DELETED);
        return studioVariableMapper.selectList(wrapper);
    }

    @Override
    public int insert(StudioVariable entity) {
        return studioVariableMapper.insert(entity);
    }

    @Override
    public int updateWithRevision(StudioVariable entity) {
        if (entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioVariable> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioVariable::getId, entity.getId())
               .eq(StudioVariable::getRevision, entity.getRevision())
               .eq(StudioVariable::getDelFlag, NOT_DELETED)
               .set(StudioVariable::getRevision, entity.getRevision() + 1)
               .set(StudioVariable::getUpdateTime, LocalDateTime.now())
               .set(entity.getUpdateBy() != null, StudioVariable::getUpdateBy, entity.getUpdateBy())
               .set(entity.getName() != null, StudioVariable::getName, entity.getName())
               .set(entity.getValue() != null, StudioVariable::getValue, entity.getValue())
               .set(entity.getValueType() != null, StudioVariable::getValueType, entity.getValueType())
               .set(entity.getSortNo() != null, StudioVariable::getSortNo, entity.getSortNo());
        return studioVariableMapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioVariable> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioVariable::getId, ids)
               .eq(StudioVariable::getDelFlag, NOT_DELETED)
               .set(StudioVariable::getDelFlag, DELETED)
               .set(StudioVariable::getUpdateTime, LocalDateTime.now());
        int rows = studioVariableMapper.update(null, wrapper);
        log.debug("[StudioVariable] 逻辑删除 {} 条, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByPageIds(List<Long> pageIds) {
        if (pageIds == null || pageIds.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioVariable> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioVariable::getPageId, pageIds)
               .eq(StudioVariable::getScope, SCOPE_PAGE)
               .eq(StudioVariable::getDelFlag, NOT_DELETED)
               .set(StudioVariable::getDelFlag, DELETED)
               .set(StudioVariable::getUpdateTime, LocalDateTime.now());
        int rows = studioVariableMapper.update(null, wrapper);
        log.debug("[StudioVariable] 按页级联软删 {} 条, pageIds={}", rows, pageIds);
        return rows;
    }

    @Override
    public int restoreByPageIds(List<Long> pageIds) {
        if (pageIds == null || pageIds.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioVariable> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioVariable::getPageId, pageIds)
               .eq(StudioVariable::getScope, SCOPE_PAGE)
               .eq(StudioVariable::getDelFlag, DELETED)
               .set(StudioVariable::getDelFlag, NOT_DELETED)
               .set(StudioVariable::getUpdateTime, LocalDateTime.now());
        int rows = studioVariableMapper.update(null, wrapper);
        log.debug("[StudioVariable] 按页恢复 {} 条, pageIds={}", rows, pageIds);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioVariable> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioVariable::getProjectId, projectId)
               .eq(StudioVariable::getDelFlag, NOT_DELETED)
               .set(StudioVariable::getDelFlag, DELETED)
               .set(StudioVariable::getUpdateTime, LocalDateTime.now());
        return studioVariableMapper.update(null, wrapper);
    }
}

package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.studio.mapper.StudioVariableMapper;
import org.flowengine.infrastructure.studio.persistence.StudioVariablePO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioVariableConverter;
import org.flowengine.studio.domain.model.entity.StudioVariable;
import org.flowengine.studio.domain.repository.StudioVariableRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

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
    public int updateWithRevision(StudioVariable entity) {
        if (entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioVariablePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioVariablePO::getId, entity.getId())
               .eq(StudioVariablePO::getRevision, entity.getRevision())
               .eq(StudioVariablePO::getDelFlag, NOT_DELETED)
               .set(StudioVariablePO::getRevision, entity.getRevision() + 1)
               .set(StudioVariablePO::getUpdateTime, LocalDateTime.now())
               .set(entity.getUpdateBy() != null, StudioVariablePO::getUpdateBy, entity.getUpdateBy())
               .set(entity.getName() != null, StudioVariablePO::getName, entity.getName())
               .set(entity.getValue() != null, StudioVariablePO::getValue, entity.getValue())
               .set(entity.getValueType() != null, StudioVariablePO::getValueType, entity.getValueType())
               .set(entity.getSortNo() != null, StudioVariablePO::getSortNo, entity.getSortNo());
        return studioVariableMapper.update(null, wrapper);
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

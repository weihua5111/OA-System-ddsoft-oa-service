package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.studio.mapper.StudioEventMapper;
import org.flowengine.studio.domain.model.entity.StudioEvent;
import org.flowengine.studio.domain.repository.StudioEventRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 事件仓储实现
 *
 * 20260923-chenweihua
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioEventRepositoryImpl implements StudioEventRepository {

    private final StudioEventMapper studioEventMapper;

    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public List<StudioEvent> selectByPageId(Long pageId) {
        LambdaQueryWrapper<StudioEvent> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioEvent::getPageId, pageId)
               .eq(StudioEvent::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioEvent::getSortNo)
               .orderByAsc(StudioEvent::getId);
        return studioEventMapper.selectList(wrapper);
    }

    @Override
    public List<StudioEvent> selectByPageAndNode(Long pageId, String nodeId) {
        String nid = nodeId == null ? "" : nodeId;
        LambdaQueryWrapper<StudioEvent> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioEvent::getPageId, pageId)
               .eq(StudioEvent::getNodeId, nid)
               .eq(StudioEvent::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioEvent::getSortNo)
               .orderByAsc(StudioEvent::getId);
        return studioEventMapper.selectList(wrapper);
    }

    @Override
    public StudioEvent selectById(Long id) {
        LambdaQueryWrapper<StudioEvent> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioEvent::getId, id).eq(StudioEvent::getDelFlag, NOT_DELETED);
        return studioEventMapper.selectOne(wrapper);
    }

    @Override
    public List<StudioEvent> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<StudioEvent> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(StudioEvent::getId, ids).eq(StudioEvent::getDelFlag, NOT_DELETED);
        return studioEventMapper.selectList(wrapper);
    }

    @Override
    public int insert(StudioEvent entity) {
        return studioEventMapper.insert(entity);
    }

    /**
     * 20260923-chenweihua: 与页面保存同口径的乐观锁。
     * 协作下两会话改同一事件时，后写者必须收到冲突而不是静默覆盖动作链。
     */
    @Override
    public int updateWithRevision(StudioEvent entity) {
        if (entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioEvent> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioEvent::getId, entity.getId())
               .eq(StudioEvent::getRevision, entity.getRevision())
               .eq(StudioEvent::getDelFlag, NOT_DELETED)
               .set(StudioEvent::getRevision, entity.getRevision() + 1)
               .set(StudioEvent::getUpdateTime, LocalDateTime.now())
               .set(entity.getUpdateBy() != null, StudioEvent::getUpdateBy, entity.getUpdateBy())
               .set(entity.getNodeId() != null, StudioEvent::getNodeId, entity.getNodeId())
               .set(entity.getScope() != null, StudioEvent::getScope, entity.getScope())
               .set(entity.getTrigger() != null, StudioEvent::getTrigger, entity.getTrigger())
               .set(entity.getTriggerParam() != null, StudioEvent::getTriggerParam, entity.getTriggerParam())
               .set(entity.getActions() != null, StudioEvent::getActions, entity.getActions())
               .set(entity.getSortNo() != null, StudioEvent::getSortNo, entity.getSortNo())
               .set(entity.getEnabled() != null, StudioEvent::getEnabled, entity.getEnabled());
        return studioEventMapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioEvent> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioEvent::getId, ids)
               .eq(StudioEvent::getDelFlag, NOT_DELETED)
               .set(StudioEvent::getDelFlag, DELETED)
               .set(StudioEvent::getUpdateTime, LocalDateTime.now());
        int rows = studioEventMapper.update(null, wrapper);
        log.debug("[StudioEvent] 逻辑删除 {} 条, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByPageIds(List<Long> pageIds) {
        if (pageIds == null || pageIds.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioEvent> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioEvent::getPageId, pageIds)
               .eq(StudioEvent::getDelFlag, NOT_DELETED)
               .set(StudioEvent::getDelFlag, DELETED)
               .set(StudioEvent::getUpdateTime, LocalDateTime.now());
        int rows = studioEventMapper.update(null, wrapper);
        log.debug("[StudioEvent] 按页级联软删 {} 条, pageIds={}", rows, pageIds);
        return rows;
    }

    @Override
    public int restoreByPageIds(List<Long> pageIds) {
        if (pageIds == null || pageIds.isEmpty()) {
            return 0;
        }
        // 与页恢复配套：把该页已软删事件一并恢复。进站前用户自删的也会回来，可接受。20260923-chenweihua
        LambdaUpdateWrapper<StudioEvent> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioEvent::getPageId, pageIds)
               .eq(StudioEvent::getDelFlag, DELETED)
               .set(StudioEvent::getDelFlag, NOT_DELETED)
               .set(StudioEvent::getUpdateTime, LocalDateTime.now());
        int rows = studioEventMapper.update(null, wrapper);
        log.debug("[StudioEvent] 按页恢复 {} 条, pageIds={}", rows, pageIds);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioEvent> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioEvent::getProjectId, projectId)
               .eq(StudioEvent::getDelFlag, NOT_DELETED)
               .set(StudioEvent::getDelFlag, DELETED)
               .set(StudioEvent::getUpdateTime, LocalDateTime.now());
        return studioEventMapper.update(null, wrapper);
    }
}

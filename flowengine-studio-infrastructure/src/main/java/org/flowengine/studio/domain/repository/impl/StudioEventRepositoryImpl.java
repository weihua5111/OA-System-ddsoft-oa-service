package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.studio.mapper.StudioEventMapper;
import org.flowengine.infrastructure.studio.persistence.StudioEventPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioEventConverter;
import org.flowengine.studio.domain.model.entity.StudioEvent;
import org.flowengine.studio.domain.repository.StudioEventRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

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

    @Override
    public List<StudioEvent> selectByPageId(Long pageId) {
        LambdaQueryWrapper<StudioEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioEventPO::getPageId, pageId)
               .eq(StudioEventPO::getDelFlag, NOT_DELETED)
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
     * 与页面保存同口径的乐观锁。
     * 协作下两会话改同一事件时，后写者必须收到冲突而不是静默覆盖动作链。
     */
    @Override
    public int updateWithRevision(StudioEvent entity) {
        if (entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioEventPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioEventPO::getId, entity.getId())
               .eq(StudioEventPO::getRevision, entity.getRevision())
               .eq(StudioEventPO::getDelFlag, NOT_DELETED)
               .set(StudioEventPO::getRevision, entity.getRevision() + 1)
               .set(StudioEventPO::getUpdateTime, LocalDateTime.now())
               .set(entity.getUpdateBy() != null, StudioEventPO::getUpdateBy, entity.getUpdateBy())
               .set(entity.getNodeId() != null, StudioEventPO::getNodeId, entity.getNodeId())
               .set(entity.getScope() != null, StudioEventPO::getScope, entity.getScope())
               .set(entity.getTrigger() != null, StudioEventPO::getTrigger, entity.getTrigger())
               .set(entity.getTriggerParam() != null, StudioEventPO::getTriggerParam, entity.getTriggerParam())
               .set(entity.getActions() != null, StudioEventPO::getActions, entity.getActions())
               .set(entity.getSortNo() != null, StudioEventPO::getSortNo, entity.getSortNo())
               .set(entity.getEnabled() != null, StudioEventPO::getEnabled, entity.getEnabled());
        return studioEventMapper.update(null, wrapper);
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

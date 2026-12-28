package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.infrastructure.studio.mapper.StudioAiDraftMapper;
import org.flowengine.infrastructure.studio.persistence.StudioAiDraftPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioAiDraftConverter;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.flowengine.studio.domain.repository.StudioAiDraftRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** Studio AI 生成草稿仓储实现（租户隔离由全局租户插件统一处理）。 */
@RequiredArgsConstructor
@Repository
public class StudioAiDraftRepositoryImpl implements StudioAiDraftRepository {

    private final StudioAiDraftMapper studioAiDraftMapper;

    @Override
    public StudioAiDraft selectById(Long id) {
        return StudioAiDraftConverter.toDomain(studioAiDraftMapper.selectById(id));
    }

    @Override
    public List<StudioAiDraft> selectListByPage(Long projectId, Long pageId, int limit) {
        LambdaQueryWrapper<StudioAiDraftPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioAiDraftPO::getProjectId, projectId)
                .eq(StudioAiDraftPO::getPageId, pageId)
                .orderByDesc(StudioAiDraftPO::getCreateTime)
                .orderByDesc(StudioAiDraftPO::getId)
                .last("LIMIT " + Math.max(1, Math.min(limit, 50)));
        return StudioAiDraftConverter.toDomainList(studioAiDraftMapper.selectList(wrapper));
    }

    @Override
    public int insert(StudioAiDraft draft) {
        StudioAiDraftPO po = StudioAiDraftConverter.toPO(draft);
        int rows = studioAiDraftMapper.insert(po);
        draft.setId(po.getId());
        return rows;
    }

    @Override
    public int markApplied(Long id, Integer expectedVersion, Integer appliedRevision,
                           Long rollbackVersionId, Long appliedVersionId) {
        LambdaUpdateWrapper<StudioAiDraftPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioAiDraftPO::getId, id)
                .eq(StudioAiDraftPO::getVersion, expectedVersion)
                .eq(StudioAiDraftPO::getStatus, "DRAFT")
                .set(StudioAiDraftPO::getStatus, "APPLIED")
                .set(StudioAiDraftPO::getAppliedRevision, appliedRevision)
                .set(StudioAiDraftPO::getRollbackVersionId, rollbackVersionId)
                .set(StudioAiDraftPO::getAppliedVersionId, appliedVersionId)
                .set(StudioAiDraftPO::getVersion, expectedVersion + 1)
                .set(StudioAiDraftPO::getUpdateTime, LocalDateTime.now());
        return studioAiDraftMapper.update(null, wrapper);
    }

    @Override
    public int markAppliedTarget(Long id, Integer expectedVersion, Long projectId, Long pageId,
                                 Integer appliedRevision, Long appliedVersionId) {
        LambdaUpdateWrapper<StudioAiDraftPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioAiDraftPO::getId, id)
                .eq(StudioAiDraftPO::getVersion, expectedVersion)
                .eq(StudioAiDraftPO::getStatus, "DRAFT")
                .set(StudioAiDraftPO::getStatus, "APPLIED")
                .set(StudioAiDraftPO::getProjectId, projectId)
                .set(StudioAiDraftPO::getPageId, pageId)
                .set(StudioAiDraftPO::getAppliedRevision, appliedRevision)
                .set(StudioAiDraftPO::getAppliedVersionId, appliedVersionId)
                .set(StudioAiDraftPO::getVersion, expectedVersion + 1)
                .set(StudioAiDraftPO::getUpdateTime, LocalDateTime.now());
        return studioAiDraftMapper.update(null, wrapper);
    }

    @Override
    public int markReverted(Long id, Integer expectedVersion, Integer newRevision) {
        LambdaUpdateWrapper<StudioAiDraftPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioAiDraftPO::getId, id)
                .eq(StudioAiDraftPO::getVersion, expectedVersion)
                .eq(StudioAiDraftPO::getStatus, "APPLIED")
                .set(StudioAiDraftPO::getStatus, "REVERTED")
                .set(StudioAiDraftPO::getAppliedRevision, newRevision)
                .set(StudioAiDraftPO::getVersion, expectedVersion + 1)
                .set(StudioAiDraftPO::getUpdateTime, LocalDateTime.now());
        return studioAiDraftMapper.update(null, wrapper);
    }
}
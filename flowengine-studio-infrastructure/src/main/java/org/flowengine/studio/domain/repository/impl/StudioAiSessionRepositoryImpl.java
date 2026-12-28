package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.infrastructure.studio.mapper.StudioAiSessionMapper;
import org.flowengine.infrastructure.studio.persistence.StudioAiSessionPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioAiSessionConverter;
import org.flowengine.studio.domain.ai.session.StudioAiSession;
import org.flowengine.studio.domain.ai.session.StudioAiSessionRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio AI 多轮编辑会话仓储实现（租户隔离由全局租户插件统一处理）。
 * 20261227-chenweihua STUDIO-AI-10
 */
@RequiredArgsConstructor
@Repository
public class StudioAiSessionRepositoryImpl implements StudioAiSessionRepository {

    private static final int MAX_LIMIT = 50;

    private final StudioAiSessionMapper studioAiSessionMapper;

    @Override
    public int insert(StudioAiSession session) {
        StudioAiSessionPO po = StudioAiSessionConverter.toPO(session);
        int rows = studioAiSessionMapper.insert(po);
        session.setId(po.getId());
        return rows;
    }

    @Override
    public int updateContext(StudioAiSession session) {
        if (session == null || session.getId() == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioAiSessionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioAiSessionPO::getId, session.getId())
                .set(StudioAiSessionPO::getTitle, session.getTitle())
                .set(StudioAiSessionPO::getBaseRevision, session.getBaseRevision())
                .set(StudioAiSessionPO::getLastDraftId, session.getLastDraftId())
                .set(StudioAiSessionPO::getTurnCount, session.getTurnCount())
                .set(StudioAiSessionPO::getStatus, session.getStatus())
                .set(StudioAiSessionPO::getLastErrorCode, session.getLastErrorCode())
                .set(StudioAiSessionPO::getUpdateTime,
                        session.getUpdateTime() == null ? LocalDateTime.now() : session.getUpdateTime());
        // 20261228-chenweihua：wrapper.set 不经过 PO 上的 JsonbTypeHandler，jsonb 列必须显式 CAST。
        setJsonb(wrapper, "selected_node_ids", session.getSelectedNodeIdsJson());
        setJsonb(wrapper, "selection", session.getSelectionJson());
        setJsonb(wrapper, "last_patch", session.getLastPatchJson());
        setJsonb(wrapper, "history", session.getHistoryJson());
        return studioAiSessionMapper.update(null, wrapper);
    }

    /** jsonb 列显式 CAST 写入（参数化绑定，空值置 NULL）。 */
    private static void setJsonb(LambdaUpdateWrapper<StudioAiSessionPO> wrapper, String column, String json) {
        if (json == null) {
            wrapper.setSql(column + " = NULL");
        } else {
            wrapper.setSql(column + " = CAST({0} AS jsonb)", json);
        }
    }

    @Override
    public StudioAiSession selectById(Long id) {
        if (id == null) {
            return null;
        }
        return StudioAiSessionConverter.toDomain(studioAiSessionMapper.selectById(id));
    }

    @Override
    public StudioAiSession selectBySessionId(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return null;
        }
        LambdaQueryWrapper<StudioAiSessionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioAiSessionPO::getSessionId, sessionId.trim()).last("LIMIT 1");
        List<StudioAiSessionPO> rows = studioAiSessionMapper.selectList(wrapper);
        return rows == null || rows.isEmpty() ? null : StudioAiSessionConverter.toDomain(rows.get(0));
    }

    @Override
    public List<StudioAiSession> selectListByCondition(Long projectId, Long pageId, String userId, String status,
                                                       int limit) {
        LambdaQueryWrapper<StudioAiSessionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(projectId != null, StudioAiSessionPO::getProjectId, projectId)
                .eq(pageId != null, StudioAiSessionPO::getPageId, pageId)
                .eq(userId != null && !userId.isBlank(), StudioAiSessionPO::getUserId, userId)
                .eq(status != null && !status.isBlank(), StudioAiSessionPO::getStatus, status)
                .orderByDesc(StudioAiSessionPO::getUpdateTime)
                .orderByDesc(StudioAiSessionPO::getId)
                .last("LIMIT " + Math.max(1, Math.min(limit, MAX_LIMIT)));
        return StudioAiSessionConverter.toDomainList(studioAiSessionMapper.selectList(wrapper));
    }
}

package org.flowengine.studio.domain.ai.session;

import java.util.List;

/**
 * Studio AI 多轮编辑会话仓储（领域端口；租户隔离由持久化层全局租户插件统一处理）。
 * 20261227-chenweihua STUDIO-AI-10
 */
public interface StudioAiSessionRepository {

    /** 新增会话，主键由持久化侧生成并回写实体。 */
    int insert(StudioAiSession session);

    /**
     * 更新会话上下文可变字段（title/选区/baseRevision/lastDraftId/lastPatch/history/turnCount/
     * status/lastErrorCode/updateTime）。按主键定位；不修改 session_id/user_id/created_by/create_time。
     */
    int updateContext(StudioAiSession session);

    /** 按主键查询。 */
    StudioAiSession selectById(Long id);

    /** 按 sessionId 查询（租户内唯一）。 */
    StudioAiSession selectBySessionId(String sessionId);

    /**
     * 按条件查询会话列表（projectId / pageId / userId / status 均可为 null），按更新时间倒序。
     */
    List<StudioAiSession> selectListByCondition(Long projectId, Long pageId, String userId, String status, int limit);
}

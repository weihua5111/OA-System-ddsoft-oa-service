package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioAiDraft;

import java.util.List;

/**
 * Studio AI 生成草稿仓储（领域端口）。
 */
public interface StudioAiDraftRepository {

    /** 按ID查询草稿（租户隔离由持久化层统一处理）。 */
    StudioAiDraft selectById(Long id);

    /** 查询页面的最近草稿列表。 */
    List<StudioAiDraft> selectListByPage(Long projectId, Long pageId, int limit);

    /** 新增草稿，ID 由持久化侧生成并回写实体。 */
    int insert(StudioAiDraft draft);

    /**
     * 草稿 DRAFT → APPLIED 原子更新（乐观锁 version + 状态 CAS）。
     *
     * @return 影响行数；0 表示已被并发处理或状态已变化
     */
    int markApplied(Long id, Integer expectedVersion, Integer appliedRevision,
                    Long rollbackVersionId, Long appliedVersionId);

    /**
     * 草稿 APPLIED → REVERTED 原子更新（乐观锁 version + 状态 CAS）。
     *
     * @return 影响行数；0 表示已被并发处理或状态已变化
     */
    int markReverted(Long id, Integer expectedVersion, Integer newRevision);
}
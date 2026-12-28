package org.flowengine.studio.domain.ai.generation;

import java.util.List;

/**
 * Studio AI 生成 run 记录仓储（领域端口；租户隔离由持久化层全局租户插件统一处理）。
 * 20261227-chenweihua STUDIO-AI-08
 */
public interface StudioAiGenerationRepository {

    /** 新增 run 记录，主键由持久化侧生成并回写实体。 */
    int insert(StudioAiGeneration generation);

    /**
     * 更新 run 记录的可变摘要字段（状态/模型/token/耗时/修复次数/错误码/摘要 JSON/关联 ID）。
     * 按主键定位；不修改 run_id / user_id / intent / created_by / create_time。
     */
    int updateRun(StudioAiGeneration generation);

    /** 按主键查询。 */
    StudioAiGeneration selectById(Long id);

    /** 按 runId 查询（租户内唯一）。 */
    StudioAiGeneration selectByRunId(String runId);

    /** 按条件查询 run 列表（projectId / pageId / status 均可为 null），按创建时间倒序。 */
    List<StudioAiGeneration> selectListByCondition(Long projectId, Long pageId, String status, int limit);
}

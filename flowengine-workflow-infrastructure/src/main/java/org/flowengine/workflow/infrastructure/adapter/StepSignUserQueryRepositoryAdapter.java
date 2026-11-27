package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.repository.StepSignUserQueryRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.springframework.stereotype.Component;

/**
 * {@link StepSignUserQueryRepository} 的 infrastructure 实现（薄委托）。
 *
 * <p>20261015-P1-7b：把 {@code WorkflowTaskFrontendCompatController#batchCounts}
 * 里对 {@code StepSignUserMapper} 的两个计数直连收敛到此。两个 COUNT 都带
 * 「同人双写去重」语义，SQL 由 Mapper 侧维护，适配器只做转发，
 * 避免在 Java 侧重写时漏掉 GROUP BY / DISTINCT 导致角标与列表对不上。
 *
 * <p>本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class StepSignUserQueryRepositoryAdapter implements StepSignUserQueryRepository {

    private final StepSignUserMapper stepSignUserMapper;

    /**
     * 20261126-chenweihua 按实例+步骤读签字人行，PO→领域 record 薄转换。
     */
    @Override
    public java.util.List<org.flowengine.workflow.domain.model.user.StepSignUserRow> listByInstIdAndStepId(String instId, String stepId) {
        return stepSignUserMapper.selectSignRowsByInstIdAndStepId(instId, stepId).stream()
                .map(po -> new org.flowengine.workflow.domain.model.user.StepSignUserRow(
                        po.getUserId(), po.getUserType(), po.getDealStatus(), po.getTaskId()))
                .toList();
    }

    /**
     * 统计某用户的待办数量（已按 (inst_id, step_id, user_id) 去重）。
     */
    @Override
    public long countTodoByUserId(String userId) {
        return stepSignUserMapper.countTodoByUserId(userId);
    }

    /**
     * 统计某用户已办理中、对应流程 status===1 的实例数（DISTINCT 去重）。
     */
    @Override
    public long countDoneByUserIdStatus1(String userId) {
        return stepSignUserMapper.countDoneByUserIdStatus1(userId);
    }

    /**
     * 20261127-chenweihua（收回规则变更）：实际下推人。SQL 口径由 Mapper 维护，
     * 这里只把「每实例一行」的结果转成 instId → userId 的索引。
     */
    @Override
    public java.util.Map<String, String> lastPusherUserIds(java.util.List<String> instIds) {
        java.util.Map<String, String> result = new java.util.HashMap<>();
        if (instIds == null || instIds.isEmpty()) {
            return result;
        }
        for (var po : stepSignUserMapper.selectLastPusherByInstIds(instIds)) {
            // PO 的实例ID兼容 getter 是 getInstid()（无 getInstId()），沿用旧 oa-jees 命名
            if (po != null && po.getInstid() != null && po.getUserId() != null) {
                result.putIfAbsent(po.getInstid(), po.getUserId());
            }
        }
        return result;
    }

    /**
     * 20261127-chenweihua（收回规则变更）：当前步骤已读实例集合。
     */
    @Override
    public java.util.Set<String> listReadInstIdsAtCurrentStep(java.util.List<String> instIds) {
        if (instIds == null || instIds.isEmpty()) {
            return java.util.Set.of();
        }
        return new java.util.HashSet<>(stepSignUserMapper.selectReadInstIdsAtCurrentStep(instIds));
    }
}

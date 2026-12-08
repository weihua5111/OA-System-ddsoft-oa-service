package org.flowengine.workflow.domain.service;

import org.flowengine.workflow.domain.model.instance.InstStepBrief;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 步骤表（fe_wf_inst_step）与 Flowable 运行时任务的双轨一致性对账。
 *
 * <p>20261208-chenweihua：流程步骤有两套视图——Flowable 引擎的 ACT_RU 任务与业务侧
 * 自研步骤表。二者由不同写入路径维护，历史遗留的"流程已流转但步骤表未推进 / 已结束
 * 实例残留当前步骤"无法在写入时即时发现。本服务只做<b>只读对账计算</b>：由调用方注入
 * 两侧快照，输出不一致清单供告警或健康探针使用，不接触数据库、不修改任何写入路径，
 * 因此对线上行为零影响。</p>
 *
 * <p>对账口径刻意保守：只按实例维度比对"是否有当前步骤"，不比对办理人/步骤名的严格一致，
 * 因为步骤名可配置化改写、办理人存在逗号串与多人合并的差异，严格比对会产生大量假阳性。</p>
 */
public final class InstStepReconciliationService {

    /**
     * 不一致类型。
     */
    public enum DiscrepancyType {
        /** Flowable 有活跃任务，但步骤表没有对应的当前步骤 */
        FLOWABLE_ONLY,
        /** 步骤表有当前步骤，但 Flowable 已无活跃任务（可能已结束或历史残留） */
        STEP_ONLY
    }

    /**
     * 一条对账差异。
     */
    public static final class Discrepancy {
        private final String instId;
        private final DiscrepancyType type;
        private final Set<String> flowableStepIds;
        private final Set<String> stepTableSteps;

        Discrepancy(String instId, DiscrepancyType type,
                    Set<String> flowableStepIds, Set<String> stepTableSteps) {
            this.instId = instId;
            this.type = type;
            this.flowableStepIds = flowableStepIds;
            this.stepTableSteps = stepTableSteps;
        }

        public String getInstId() {
            return instId;
        }

        public DiscrepancyType getType() {
            return type;
        }

        public Set<String> getFlowableStepIds() {
            return Collections.unmodifiableSet(flowableStepIds);
        }

        public Set<String> getStepTableSteps() {
            return Collections.unmodifiableSet(stepTableSteps);
        }
    }

    /**
     * 按实例维度对账。
     *
     * @param activeTasks Flowable 活跃任务，元素为 [instId, stepId]，允许为 null
     * @param currentSteps 步骤表当前步骤摘要，允许为 null
     * @return 差异清单；两侧完全一致时为空列表。同一实例若两侧都有数据则不报差异。
     */
    public List<Discrepancy> reconcile(Collection<TaskRef> activeTasks,
                                       Collection<InstStepBrief> currentSteps) {
        Map<String, Set<String>> flowableByInst = new LinkedHashMap<>();
        if (activeTasks != null) {
            for (TaskRef ref : activeTasks) {
                if (ref == null || ref.instId == null || ref.instId.isBlank()) {
                    continue;
                }
                flowableByInst.computeIfAbsent(ref.instId, k -> new LinkedHashSet<>())
                        .add(ref.stepId);
            }
        }

        Map<String, Set<String>> stepByInst = new LinkedHashMap<>();
        if (currentSteps != null) {
            for (InstStepBrief brief : currentSteps) {
                if (brief == null || brief.getInstId() == null || brief.getInstId().isBlank()) {
                    continue;
                }
                stepByInst.computeIfAbsent(brief.getInstId(), k -> new LinkedHashSet<>())
                        .add(brief.getStepName());
            }
        }

        List<Discrepancy> result = new ArrayList<>();
        Set<String> allInstIds = new LinkedHashSet<>(flowableByInst.keySet());
        allInstIds.addAll(stepByInst.keySet());
        for (String instId : allInstIds) {
            boolean inFlowable = flowableByInst.containsKey(instId);
            boolean inStepTable = stepByInst.containsKey(instId);
            if (inFlowable && !inStepTable) {
                result.add(new Discrepancy(instId, DiscrepancyType.FLOWABLE_ONLY,
                        flowableByInst.get(instId), Collections.emptySet()));
            } else if (!inFlowable && inStepTable) {
                result.add(new Discrepancy(instId, DiscrepancyType.STEP_ONLY,
                        Collections.emptySet(), stepByInst.get(instId)));
            }
        }
        return result;
    }

    /**
     * Flowable 活跃任务引用（instId + stepId 的只读值对象）。
     */
    public static final class TaskRef {
        private final String instId;
        private final String stepId;

        public TaskRef(String instId, String stepId) {
            this.instId = instId;
            this.stepId = stepId;
        }

        public String getInstId() {
            return instId;
        }

        public String getStepId() {
            return stepId;
        }
    }
}

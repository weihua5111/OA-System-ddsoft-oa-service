package org.flowengine.workflow.application.workflow.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.gateway.OrphanCleanupGateway;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.runtime.Execution;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 流程实例孤儿清理任务。
 *
 * <p>20260724-新增：三层防御 P0 措施 —— 定时清理"启动失败的脏数据"。
 *
 * <h3>扫描规则</h3>
 * 每 5 分钟扫描一次：
 * <ul>
 *   <li>扫描"业务主表有记录但 Flowable 引擎没有 execution"的孤立实例
 *       —— 标记 {@code inst_info.status='orphan'}，由运维手工处理；</li>
 *   <li>扫描"业务主表有记录但 step_sign_user 为空"的实例
 *       —— 重新调用 startStep 补建（如果 Flowable 那边有 active task，就用 active task 的 stepId）；
 *       如果 Flowable 也没有 task，标记为 orphan；</li>
 *   <li>扫描"Flowable 引擎有 execution 但业务主表没有"的纯 Flowable 孤立记录
 *       —— 删除（{@code act_ru_execution} + 相关 {@code act_ru_task}）。</li>
 * </ul>
 *
 * <h3>为什么不做"自动修复"</h3>
 * <ul>
 *   <li>Flowable 引擎的实例一旦创建就很难"撤销"（它有 {@code act_hi_*} 历史表记录），</li>
 *   <li>业务主表的状态机复杂（start / running / suspended / ended / orphan），不能简单删，</li>
 *   <li>所以遇到"业务主表有但 Flowable 没有"这种状态，<strong>只标记 + 报警，不自动删除</strong>。</li>
 * </ul>
 *
 * <h3>失败处理</h3>
 * 整任务 @Scheduled 同时只跑一次（Spring 默认行为），异常被 catch 住不会影响下一次触发。
 * 单条实例处理失败不影响其他实例。
 *
 * @author 陈伟华
 * @since 2026-07-24
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrphanInstanceCleanupJob {

    /**
     * 孤儿清理数据访问网关（domain 端口）。
     *
     * 20261015-P1-5b：原先本任务直接注入 JdbcTemplate，跨 fe_wf_inst_info /
     * fe_wf_step_sign_user / act_ru_* 三组表做 SQL。这些 SQL 属「跨边界一致性探测」，
     * 不属于任何单一聚合的仓储职责，故收敛为独立端口由 infrastructure 实现。
     */
    private final OrphanCleanupGateway orphanCleanupGateway;
    private final ProcessEngine processEngine;

    /** 阈值：启动后超过这个分钟还没"引擎完整"就视为可疑。默认 5 分钟。 */
    @Value("${flowengine.orphan-cleanup.threshold-minutes:5}")
    private int thresholdMinutes;

    /** 单次最大处理数量，防止大事务。 */
    @Value("${flowengine.orphan-cleanup.batch-size:50}")
    private int batchSize;

    /** 状态值：孤儿（业务主表有但 Flowable 无） */
    private static final int STATUS_ORPHAN = 99;

    /**
     * P2-12：这里原先定义 `STATUS_RUNNING = 1`，与
     * {@code ProcessInstanceManagementInfraService} 的 `STATUS_APPLY = 1 / STATUS_RUNNING = 2`
     * 直接冲突。按权威取值，1 是"申请中"、2 才是"执行中"，也就是说本任务一直只扫"申请中"
     * 的实例，真正"执行中"且缺 step_sign_user 的实例永远进不了扫描范围 —— 而这恰恰是
     * "流程卡住、待办为 0"的典型形态。改为显式按权威语义定义，并把两类状态都纳入扫描。
     */
    private static final int STATUS_APPLY = 1;
    /** 状态值：执行中（与 ProcessInstanceManagementInfraService.STATUS_RUNNING 对齐） */
    private static final int STATUS_RUNNING = 2;

    /**
     * 入口：每 5 分钟执行一次。
     * cron = "0 0/5 * * * ?" = 整点 0 分、5 分、10 分……
     */
    @Scheduled(cron = "0 0/5 * * * ?")
    public void cleanup() {
        long start = System.currentTimeMillis();
        try {
            // 20261015-chenweihua：类型 A 的结果要传给类型 B 做排除。
            // 类型 A = 「inst_info 在、Flowable 无 execution」，类型 B = 「inst_info 在、step_sign_user 为空」，
            // 若一个实例同时满足两者（启动彻底失败的典型形态），它会在两条扫描里各告警一次，
            // 而且类型 B 那句「等下一次扫描升级为 orphan」其实本轮类型 A 就已经把它标成 orphan 了 ——
            // 两条互相矛盾的信息同时落到日志里，运维无法判断以哪条为准。
            // 让类型 A 先跑，把已标记为 orphan 的 instId 回传给类型 B 跳过，告警不再重复。
            TypeAResult typeA = scanTypeA_InstInfoWithoutFlowable();
            int rebuiltSignuser = scanTypeB_InstInfoWithoutSignUser(typeA.markedInstIds());
            int deletedActRu = scanTypeC_FlowableWithoutInstInfo();
            long cost = System.currentTimeMillis() - start;
            log.info("[OrphanCleanup] 完成: instInfoOrphan={}, rebuiltSignuser={}, deletedFlowable={}, 耗时={}ms",
                    typeA.count(), rebuiltSignuser, deletedActRu, cost);
        } catch (Exception e) {
            log.error("[OrphanCleanup] 任务失败，不影响下次执行: {}", e.getMessage(), e);
        }
    }

    /**
     * 类型 A 的扫描结果。
     *
     * @param count         本轮实际被标记为 orphan 的实例数
     * @param markedInstIds 本轮实际标记成功的实例 ID，供类型 B 排除重复告警
     */
    private record TypeAResult(int count, java.util.Set<String> markedInstIds) {
    }

    /**
     * 类型 A：业务主表有，但 Flowable 引擎没对应 execution。
     * 处理：把 inst_info.status 标记为 orphan（不删，保留证据）。
     */
    private TypeAResult scanTypeA_InstInfoWithoutFlowable() {
        // 20260725-修复：INTERVAL '? minutes' 中 ? 被单引号字面化，导致占位符数量不足。
        // 改用 make_interval(mins => ?)，PG 9.4+ 原生支持，参数为整数。
        List<Map<String, Object>> rows = orphanCleanupGateway.selectOrphanInstIds(
                STATUS_APPLY, STATUS_RUNNING, thresholdMinutes, batchSize);
        int count = 0;
        java.util.Set<String> markedInstIds = new java.util.HashSet<>();
        for (Map<String, Object> row : rows) {
            String instId = (String) row.get("inst_id");
            try {
                // P2-12：补上状态前置条件。原 SQL 只按 inst_id 更新，扫描到执行的这几十毫秒里
                // 实例若已被正常推进到"已办结"，会被这条 UPDATE 反向改回孤儿状态。
                // 加 status IN (申请中, 执行中) 后，抢不到行就返回 0，本轮跳过。
                int updated = orphanCleanupGateway.markStatusOrphan(
                        STATUS_ORPHAN, instId, STATUS_APPLY, STATUS_RUNNING);
                if (updated > 0) {
                    count++;
                    markedInstIds.add(instId);
                    log.warn("[OrphanCleanup] 类型A: instId={} 标记为 orphan（业务主表在但 Flowable 没有 execution）", instId);
                }
            } catch (Exception e) {
                log.error("[OrphanCleanup] 类型A 处理失败: instId={}, err={}", instId, e.getMessage());
            }
        }
        return new TypeAResult(count, markedInstIds);
    }

    /**
     * 类型 B：业务主表有，但 step_sign_user 一条都没有。
     *
     * <p>本方法只做「告警与分流」，不做任何写操作 —— 真正补建待办需要走
     * {@code WorkflowStartStepApplicationService.initStartStep}，它必须在主事务内执行，
     * 由运维通过 {@code /workflow/workflow/restartStep} 手动触发。因此返回值语义为
     * 「需人工介入的实例数」，不再对外声称"已重建"。
     *
     * @param alreadyOrphanedByTypeA 类型 A 本轮已标记为 orphan 的实例 ID，这些实例不再重复告警
     * @return 需人工介入的实例数（Flowable 有 task、确实需要补建 sign_user 的条数）
     */
    private int scanTypeB_InstInfoWithoutSignUser(java.util.Set<String> alreadyOrphanedByTypeA) {
        // 20260725-修复：
        //   1) INTERVAL '? minutes' 占位符问题 -> make_interval(mins => ?)
        //   2) 字段名对齐：
        //      - fe_wf_inst_info 是 current_step_id / current_step_name / taskid (非 step_id / step_name / task_id)
        //      - fe_wf_step_sign_user 是 inst_id (非 instid)
        List<Map<String, Object>> rows = orphanCleanupGateway.selectInstIdsWithoutSignUser(
                STATUS_APPLY, STATUS_RUNNING, thresholdMinutes, batchSize);
        // 20261015-chenweihua：这里原先批量把 InstInfo 装进 Map，再在循环里 map.get 判空，
        // 但整个循环只用到「实例是否还存在」这一个布尔信息 —— 实体读回来只为判空，属于纯浪费。
        // 后来一度改成「批量查 id 装 Set」，但那个预取同样无效：候选行本身就是
        // selectInstIdsWithoutSignUser 从 fe_wf_inst_info 里选出来的，instInfoRepository.findByInstIds
        // 查的是同一张表，用自己筛出的 id 去问自己「你在不在」，答案恒为在。
        // 现在只保留真正有值的过滤：非空 + 剔除类型 A 本轮已标 orphan 的实例，避免重复告警。
        List<String> candidateInstIds = rows.stream()
                .map(row -> (String) row.get("inst_id"))
                .filter(java.util.Objects::nonNull)
                .filter(id -> !alreadyOrphanedByTypeA.contains(id))
                .distinct()
                .toList();
        if (candidateInstIds.isEmpty()) {
            return 0;
        }

        int suspectedCount = 0;
        for (String instId : candidateInstIds) {
            try {
                // 检查 Flowable 是否有 active task
                boolean hasActiveTask = false;
                try {
                    List<Execution> executions = processEngine.getRuntimeService()
                            .createExecutionQuery()
                            .processInstanceBusinessKey(instId)
                            .onlyChildExecutions()
                            .list();
                    hasActiveTask = !executions.isEmpty();
                } catch (Exception e) {
                    log.warn("[OrphanCleanup] 类型B 查 Flowable 失败: instId={}, err={}", instId, e.getMessage());
                }
                // 20261015-chenweihua：原实现在两个分支之外无条件 count++，于是返回值等于
                // 「候选条数」而非「实际补建条数」，日志里的 rebuiltSignuser 长期虚高，
                // 看数字以为补建了一批待办，实际上一条都没写库。
                // 现在只把「Flowable 确有 task、确实需要人工补建」的计入。
                if (hasActiveTask) {
                    // Flowable 有 task 但 step_sign_user 缺失 → 触发手动补建
                    // 这里只记录日志，真实的补建由调用方通过 /workflow/workflow/restartStep 触发
                    // 因为补建需要走 WorkflowStartStepApplicationService.initStartStep，
                    // 它在主事务里执行，本定时任务不主动调（避免 30s 内反复触发）。
                    suspectedCount++;
                    log.warn("[OrphanCleanup] 类型B: instId={} step_sign_user 缺失但 Flowable 有 task，需人工触发 /workflow/workflow/restartStep 补建", instId);
                }
                // Flowable 亦无 task 的分支不再单独告警：类型 A 的后续扫描会把它标成 orphan，
                // 这里再喊一句「等下一次扫描升级」只会制造重复噪音。
            } catch (Exception e) {
                log.error("[OrphanCleanup] 类型B 处理失败: instId={}, err={}", instId, e.getMessage());
            }
        }
        return suspectedCount;
    }

    /**
     * 类型 C：Flowable 引擎有 execution，但业务主表没有 inst_info。
     * 处理：通过引擎 API 按流程实例级联删除全部运行时数据（execution 树 + task + variable 等）。
     * 这是"待办 5 条 / 流程实例 0 条"的最常见形态 —— 历史脏数据。
     */
    private int scanTypeC_FlowableWithoutInstInfo() {
        // 1. 找到所有 Flowable 业务键在 inst_info 里不存在的流程实例（按 proc_inst_id_ 去重）
        List<Map<String, Object>> rows = orphanCleanupGateway.selectFlowableExecWithoutInstInfo(batchSize);
        int count = 0;
        for (Map<String, Object> row : rows) {
            String procInstId = (String) row.get("proc_inst_id");
            String bizKey = (String) row.get("inst_id");
            try {
                // 20261121-chenweihua：改用 Flowable 引擎 API 级联删除。
                // 原实现手写 SQL 只删 task/variable/自身单行 execution：当该行是父执行
                // （被子执行的 parent_id_ 引用）时直接违反 act_fk_exe_parent 外键报错，
                // 且子执行、identitylink、job 等运行时行清不掉，脏数据每轮扫描反复失败。
                // deleteProcessInstance 由引擎按内部顺序删除整棵执行树及全部关联运行时数据，
                // 历史表（act_hi_*）保留作为证据，与本任务「只清运行时」的语义一致。
                processEngine.getRuntimeService().deleteProcessInstance(procInstId,
                        "孤儿清理：业务主表无对应实例");
                count++;
                log.warn("[OrphanCleanup] 类型C: 删除孤立 Flowable 流程实例: procInstId={}, instId={}", procInstId, bizKey);
            } catch (Exception e) {
                log.error("[OrphanCleanup] 类型C 处理失败: procInstId={}, instId={}, err={}",
                        procInstId, bizKey, e.getMessage());
            }
        }
        return count;
    }
}

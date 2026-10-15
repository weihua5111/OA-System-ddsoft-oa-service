package org.flowengine.workflow.application.workflow.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.util.BatchQueryUtil;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.runtime.Execution;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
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

    private final JdbcTemplate jdbcTemplate;
    private final InstInfoRepository instInfoRepository;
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
            int markedOrphan = scanTypeA_InstInfoWithoutFlowable();
            int rebuiltSignuser = scanTypeB_InstInfoWithoutSignUser();
            int deletedActRu = scanTypeC_FlowableWithoutInstInfo();
            long cost = System.currentTimeMillis() - start;
            log.info("[OrphanCleanup] 完成: instInfoOrphan={}, rebuiltSignuser={}, deletedFlowable={}, 耗时={}ms",
                    markedOrphan, rebuiltSignuser, deletedActRu, cost);
        } catch (Exception e) {
            log.error("[OrphanCleanup] 任务失败，不影响下次执行: {}", e.getMessage(), e);
        }
    }

    /**
     * 类型 A：业务主表有，但 Flowable 引擎没对应 execution。
     * 处理：把 inst_info.status 标记为 orphan（不删，保留证据）。
     */
    private int scanTypeA_InstInfoWithoutFlowable() {
        // 20260725-修复：INTERVAL '? minutes' 中 ? 被单引号字面化，导致占位符数量不足。
        // 改用 make_interval(mins => ?)，PG 9.4+ 原生支持，参数为整数。
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT inst_id FROM fe_wf_inst_info " +
                        "WHERE status IN (?, ?) AND del_flag = 0 " +
                        "AND create_time < (NOW() - make_interval(mins => ?)) " +
                        "AND NOT EXISTS (SELECT 1 FROM act_ru_execution e " +
                        "                 WHERE e.business_key_ = fe_wf_inst_info.inst_id) " +
                        "LIMIT ?",
                STATUS_APPLY, STATUS_RUNNING, thresholdMinutes, batchSize);
        int count = 0;
        for (Map<String, Object> row : rows) {
            String instId = (String) row.get("inst_id");
            try {
                // P2-12：补上状态前置条件。原 SQL 只按 inst_id 更新，扫描到执行的这几十毫秒里
                // 实例若已被正常推进到"已办结"，会被这条 UPDATE 反向改回孤儿状态。
                // 加 status IN (申请中, 执行中) 后，抢不到行就返回 0，本轮跳过。
                int updated = jdbcTemplate.update(
                        "UPDATE fe_wf_inst_info SET status = ?, update_time = NOW() " +
                                "WHERE inst_id = ? AND status IN (?, ?)",
                        STATUS_ORPHAN, instId, STATUS_APPLY, STATUS_RUNNING);
                if (updated > 0) {
                    count++;
                    log.warn("[OrphanCleanup] 类型A: instId={} 标记为 orphan（业务主表在但 Flowable 没有 execution）", instId);
                }
            } catch (Exception e) {
                log.error("[OrphanCleanup] 类型A 处理失败: instId={}, err={}", instId, e.getMessage());
            }
        }
        return count;
    }

    /**
     * 类型 B：业务主表有，但 step_sign_user 一条都没有。
     * 处理：尝试重新补建待办（如果 Flowable 那边有 active task，可以用 active task 的 stepId）。
     * 如果 Flowable 那边也没 task，又会落到类型 A 的下一次扫描 → 标记 orphan。
     */
    private int scanTypeB_InstInfoWithoutSignUser() {
        // 20260725-修复：
        //   1) INTERVAL '? minutes' 占位符问题 -> make_interval(mins => ?)
        //   2) 字段名对齐：
        //      - fe_wf_inst_info 是 current_step_id / current_step_name / taskid (非 step_id / step_name / task_id)
        //      - fe_wf_step_sign_user 是 inst_id (非 instid)
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT i.inst_id, i.proc_id, i.proc_key, i.starter, i.current_step_id AS step_id, i.current_step_name AS step_name, i.taskid AS task_id " +
                        "FROM fe_wf_inst_info i " +
                        "WHERE i.status IN (?, ?) AND i.del_flag = 0 " +
                        "AND i.create_time < (NOW() - make_interval(mins => ?)) " +
                        "AND NOT EXISTS (SELECT 1 FROM fe_wf_step_sign_user s " +
                        "                 WHERE s.inst_id = i.inst_id AND s.del_flag = 0) " +
                        "LIMIT ?",
                STATUS_APPLY, STATUS_RUNNING, thresholdMinutes, batchSize);
        int count = 0;
        // 批量取回实例，替代循环内逐个 selectByInstId（原本每条候选记录一次查询）。
        // 后续只以「实例是否存在」作为判据，用索引查找即可，不需要按候选顺序迭代。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        List<String> candidateInstIds = rows.stream()
                .map(row -> (String) row.get("inst_id"))
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        List<InstInfo> instInfos = BatchQueryUtil.queryInBatches(
                candidateInstIds, BatchQueryUtil.DEFAULT_BATCH_SIZE, instInfoRepository::findByInstIds);
        Map<String, InstInfo> instMap = new java.util.HashMap<>(Math.max(16, instInfos.size() * 2));
        for (InstInfo inst : instInfos) {
            instMap.putIfAbsent(inst.getInstId(), inst);
        }

        for (Map<String, Object> row : rows) {
            String instId = (String) row.get("inst_id");
            try {
                InstInfo inst = instMap.get(instId);
                if (inst == null) {
                    continue;
                }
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
                if (hasActiveTask) {
                    // Flowable 有 task 但 step_sign_user 缺失 → 触发手动补建
                    // 这里只记录日志，真实的补建由调用方通过 /workflow/workflow/restartStep 触发
                    // 因为补建需要走 WorkflowStartStepApplicationService.initStartStep，
                    // 它在主事务里执行，本定时任务不主动调（避免 30s 内反复触发）。
                    log.warn("[OrphanCleanup] 类型B: instId={} step_sign_user 缺失但 Flowable 有 task，需人工触发 /workflow/workflow/restartStep 补建", instId);
                } else {
                    log.warn("[OrphanCleanup] 类型B: instId={} step_sign_user 缺失且 Flowable 无 task，等下一次扫描升级为 orphan", instId);
                }
                count++;
            } catch (Exception e) {
                log.error("[OrphanCleanup] 类型B 处理失败: instId={}, err={}", instId, e.getMessage());
            }
        }
        return count;
    }

    /**
     * 类型 C：Flowable 引擎有 execution，但业务主表没有 inst_info。
     * 处理：删除 Flowable 记录（act_ru_execution + act_ru_task + act_ru_variable）。
     * 这是"待办 5 条 / 流程实例 0 条"的最常见形态 —— 历史脏数据。
     */
    private int scanTypeC_FlowableWithoutInstInfo() {
        // 1. 找到所有 Flowable 业务键在 inst_info 里不存在的 execution
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT e.id_ AS exec_id, e.business_key_ AS inst_id " +
                        "FROM act_ru_execution e " +
                        "WHERE e.business_key_ IS NOT NULL " +
                        "AND NOT EXISTS (SELECT 1 FROM fe_wf_inst_info i " +
                        "                 WHERE i.inst_id = e.business_key_) " +
                        "LIMIT ?",
                batchSize);
        int count = 0;
        for (Map<String, Object> row : rows) {
            String execId = (String) row.get("exec_id");
            String bizKey = (String) row.get("inst_id");
            try {
                // 删除 act_ru_task（FK 关联到 act_ru_execution）
                jdbcTemplate.update("DELETE FROM act_ru_task WHERE execution_id_ = ?", execId);
                // 删除 act_ru_variable（同 execution_id_ 关联）
                jdbcTemplate.update("DELETE FROM act_ru_variable WHERE execution_id_ = ?", execId);
                // 删除 act_ru_execution
                jdbcTemplate.update("DELETE FROM act_ru_execution WHERE id_ = ?", execId);
                count++;
                log.warn("[OrphanCleanup] 类型C: 删除孤立 Flowable execution: execId={}, instId={}", execId, bizKey);
            } catch (Exception e) {
                log.error("[OrphanCleanup] 类型C 处理失败: execId={}, instId={}, err={}",
                        execId, bizKey, e.getMessage());
            }
        }
        return count;
    }
}

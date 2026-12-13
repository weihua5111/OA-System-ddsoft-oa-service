package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.step.StepTimeoutFired;

import java.util.List;

/**
 * 步骤超时附加操作的幂等标记仓储端口（AD-002 第十二批）。
 * <p>
 * 等价替换 StepTimeoutAppendFunJob 对 StepTimeoutFiredMapper 的直连。
 * 本表（fe_wf_step_timeout_fired）当前仅该扫描器消费，端口刻意最小化：
 * 只做「批量取超时候选」与「抢占式写入触发标记」两件事，SQL 口径全部留在适配器。
 */
public interface StepTimeoutFiredRepository {

    /**
     * 扫描超时的当前步骤候选。
     * <p>
     * 等价转发 {@code StepTimeoutFiredMapper#selectTimeoutCandidates} 自定义 SQL，
     * 限办口径/附加操作过滤/按实例版本精确匹配/NOT EXISTS 去重/LIMIT 200 逐字保留，
     * 端口不追加任何加工；单次返回不超过 200 条。
     *
     * @return 候选行列表（instId/stepId/stepName/receiveTime/limitTime 有值，firedAt 恒 null）
     */
    List<StepTimeoutFired> findTimeoutCandidates();

    /**
     * 抢占触发标记（ON CONFLICT DO NOTHING 原样转发）。
     *
     * @return 1 表示抢到，0 表示其它线程/实例已抢先
     */
    int insertIfAbsent(String instId, String stepId);
}

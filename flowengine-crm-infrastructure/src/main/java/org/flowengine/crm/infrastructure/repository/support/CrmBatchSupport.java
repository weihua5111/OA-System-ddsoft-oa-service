package org.flowengine.crm.infrastructure.repository.support;

import org.apache.ibatis.executor.BatchResult;

import java.util.List;

/**
 * CRM 批量写影响行数统一口径。
 *
 * <p>批量 updateById 走 JDBC batch，驱动不逐行回报时 MyBatis 给出
 * {@code Statement.SUCCESS_NO_INFO(-2)}：语句执行成功、只是行数未知。
 * 直接 {@code Arrays.stream(updateCounts).sum()} 会把 -2 当负数累加，
 * 一次成功的批量更新被算成 0 行甚至负数，调用方误判为「没改到」。
 *
 * <p>统一语义：-2（及其它负数码）按 1 计 —— 成功一条算一条；
 * results 为 null 或某批 updateCounts 为 null 计 0。
 * 各仓储不再各自维护求和逻辑，避免口径再次分叉。
 */
public final class CrmBatchSupport {

    private CrmBatchSupport() {
    }

    /**
     * 汇总批量更新的影响行数。
     *
     * @param results mapper.updateById(Collection) 返回的批次结果
     * @return 真实影响行数；SUCCESS_NO_INFO 按每条语句 1 行计
     */
    public static int sumAffected(List<BatchResult> results) {
        if (results == null) {
            return 0;
        }
        int affected = 0;
        for (BatchResult result : results) {
            if (result.getUpdateCounts() == null) {
                continue;
            }
            for (int count : result.getUpdateCounts()) {
                affected += count >= 0 ? count : 1;
            }
        }
        return affected;
    }
}
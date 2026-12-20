package org.flowengine.meeting.domain.model.meeting.statistics;

/**
 * 统计看板聚合快照。口径权威 = 前端 store.stats（store.ts:790-805）/ 文档 §5.9。
 *
 * <p>单条 SQL 一次性取回全部 12 个字段，替代原先 5 个仓储 findAllForStatistics 拉全量到内存过滤。
 * 字段顺序与 StatisticsVO 一致；closeRate = done / 全部任务 × 100，为 0-100 百分比
 * （对齐 dashboard.vue:117-122），分母为 0 时 0.0。</p>
 */
public record StatisticsSnapshot(
        long total,
        long published,
        long ongoing,
        long completed,
        long today,
        long rooms,
        long roomsEnabled,
        long todayReservations,
        long pendingTasks,
        long overdueTasks,
        long signins,
        double closeRate
) {
}

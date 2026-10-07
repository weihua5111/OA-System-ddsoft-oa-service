package org.flowengine.reservation.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.reservation.domain.entity.FeRsvStatSnapshot;
import org.flowengine.reservation.domain.repository.FeRsvOrderStatQueryRepository;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import org.flowengine.reservation.domain.repository.FeRsvStatSnapshotRepository;
import org.flowengine.reservation.domain.util.StatMetricValueParser;
import org.flowengine.reservation.domain.valueobject.OrderStatAggRow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 统计快照应用服务。
 * 20261007-chenweihua：P5。从订单只读聚合（{@link FeRsvOrderStatQueryRepository}）
 * 生成快照落 fe_rsv_stat_snapshot，BI 大屏与部门导出只读快照不碰订单表——
 * 报表查询与业务表隔离，订单表永远不会被大屏的频繁轮询拖慢。
 *
 * <p>指标口径：book_count 排除已取消；done_count=status=done；
 * cancel_rate=cancel/(book+cancel)，是 <b>0~1 的小数比率</b>（不是万分比也不是百分数），
 * 分母为 0 时不产出（避免 0/0 无意义行）。noshow_count 取订单 noshow_flag='1'。
 * 全量行 dept_id=0 且 service_id=0；部门/服务细分另行落行。
 *
 * <p>比率类指标落库前统一收四位小数，BI 侧只做展示换算，不再二次缩放。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StatSnapshotApplicationService {

    private final FeRsvOrderStatQueryRepository orderStatRepository;
    private final FeRsvStatSnapshotRepository snapshotRepository;

    /**
     * 生成/刷新指定日期区间的日快照。
     * 幂等：按 uk upsert，重复执行只会覆盖 refreshTime 与值。
     *
     * @param dateFrom 起始日期（含）
     * @param dateTo   结束日期（含）
     * @return 落库快照行数
     */
    @Transactional(rollbackFor = Exception.class)
    public int generateDaily(LocalDate dateFrom, LocalDate dateTo) {
        if (dateFrom == null || dateTo == null || dateFrom.isAfter(dateTo)) {
            return 0;
        }
        List<OrderStatAggRow> rows = orderStatRepository.listOrderAgg(dateFrom, dateTo);
        LocalDateTime now = LocalDateTime.now();
        int count = 0;
        for (OrderStatAggRow row : rows) {
            count += upsertRow(row, now, "daily");
        }
        log.info("日统计快照完成 {}~{}，落库 {} 行（聚合 {} 组）", dateFrom, dateTo, count, rows.size());
        return count;
    }

    /** 小时快照（当日）：口径同日快照，period=hourly，供 BI 近实时曲线 */
    @Transactional(rollbackFor = Exception.class)
    public int generateHourly(LocalDate date) {
        if (date == null) {
            return 0;
        }
        List<OrderStatAggRow> rows = orderStatRepository.listOrderAgg(date, date);
        LocalDateTime now = LocalDateTime.now();
        int count = 0;
        for (OrderStatAggRow row : rows) {
            count += upsertRow(row, now, "hourly");
        }
        return count;
    }

    /**
     * 部门统计（管理端导出/工作台卡片）。
     * 审计修复：改为区间聚合（前端传 dateFrom/dateTo），
     * 字段对齐前端 Api.Reservation.DeptStat：{deptId, deptName, total, completed, cancelled, noshow}。
     * 逐日快照在内存按部门求和——区间最长 90 天，日快照行数最多 90×部门数，量级可控。
     *
     * @param dateFrom 起始日期（含）
     * @param dateTo   结束日期（含）
     * @return 部门统计行
     */
    public List<Map<String, Object>> deptStat(LocalDate dateFrom, LocalDate dateTo) {
        if (dateFrom == null || dateTo == null || dateFrom.isAfter(dateTo)) {
            return List.of();
        }
        // 防御性夹逼：超大区间会拖慢聚合查询
        if (dateTo.isAfter(dateFrom.plusDays(90))) {
            dateTo = dateFrom.plusDays(90);
        }
        Map<Long, Map<String, Object>> byDept = new LinkedHashMap<>();
        accumulate(byDept, snapshotRepository.listByPeriod(dateFrom, dateTo, "daily", "book_count"), "total");
        accumulate(byDept, snapshotRepository.listByPeriod(dateFrom, dateTo, "daily", "done_count"), "completed");
        accumulate(byDept, snapshotRepository.listByPeriod(dateFrom, dateTo, "daily", "cancel_count"), "cancelled");
        // 审计修复：noshow 改为读快照里的真实指标。此前恒填0（占位），
        // 而前端完成率分母含 noshow —— 分子不变分母偏大，完成率被系统性低估
        accumulate(byDept, snapshotRepository.listByPeriod(dateFrom, dateTo, "daily", "noshow_count"), "noshow");
        for (Map<String, Object> row : byDept.values()) {
            row.putIfAbsent("noshow", 0L);
            row.putIfAbsent("completed", 0L);
            row.putIfAbsent("cancelled", 0L);
            row.putIfAbsent("total", 0L);
        }
        return List.copyOf(byDept.values());
    }

    /** 快照行按部门累加（只取全服务行），初始化含 deptName */
    private void accumulate(Map<Long, Map<String, Object>> byDept, List<FeRsvStatSnapshot> rows, String key) {
        for (FeRsvStatSnapshot s : rows) {
            if (s.getServiceId() != null && s.getServiceId() != 0) {
                continue;
            }
            Map<String, Object> row = byDept.computeIfAbsent(s.getDeptId(), k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("deptId", String.valueOf(k));
                // 部门名称快照不在预约域，不回查其他服务；前端可拿 deptId 自行反显
                m.put("deptName", "部门 #" + k);
                return m;
            });
            row.merge(key, StatMetricValueParser.parseLong(s.getMetricValue()), (a, b) -> ((Number) a).longValue() + ((Number) b).longValue());
        }
    }

    // ------------------------------------------------------------------ 内部

    private int upsertRow(OrderStatAggRow row, LocalDateTime now, String period) {
        long book = row.getBookCount() == null ? 0 : row.getBookCount();
        long done = row.getDoneCount() == null ? 0 : row.getDoneCount();
        long cancel = row.getCancelCount() == null ? 0 : row.getCancelCount();
        long noshow = row.getNoshowCount() == null ? 0 : row.getNoshowCount();

        upsert(row.getStatDate(), period, row.getDeptId(), row.getServiceId(), "book_count", book, now);
        upsert(row.getStatDate(), period, row.getDeptId(), row.getServiceId(), "done_count", done, now);
        // 审计修复：cancel_count 独立成指标——此前只存 cancel_rate 比率，
        // 部门统计要展示「取消单数」时无法从比率反推
        upsert(row.getStatDate(), period, row.getDeptId(), row.getServiceId(), "cancel_count", cancel, now);
        // 审计修复：noshow_count 落库。此前部门统计里 noshow恒为 0（占位），
        // 而前端完成率的分母含 noshow，导致完成率被系统性低估
        upsert(row.getStatDate(), period, row.getDeptId(), row.getServiceId(), "noshow_count", noshow, now);
        int count = 4;
        // cancel_rate 只在分母非零时产出
        // 口径是 0~1 的小数比率（BI 侧展示时乘 100），不是万分比也不是百分数
        if (book + cancel > 0) {
            upsert(row.getStatDate(), period, row.getDeptId(), row.getServiceId(),
                    "cancel_rate", round4(cancel * 1.0 / (book + cancel)), now);
            count++;
        }
        return count;
    }

    /** 保留四位小数：比率类指标入库前收敛，避免浮点尾巴写进 jsonb */
    private static double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }

    /**
     * bizForm / sceneId 占位：统计口径不分形态与场景时统一填 booking / 0。
     *
     * <p>scene_id 是 NOT NULL 列且<b>没有 DDL DEFAULT</b>，不显式赋值直接插 NULL
     * 会撞约束——upsert 手写 SQL 绕过 MP 之后所有 NOT NULL 列都得自己兜住
     * （id / version / del_flag / scene_id 都栽过这一手）。
     */
    private void upsert(LocalDate date, String period, Long deptId, Long serviceId,
                        String metricKey, Number value, LocalDateTime now) {
        // 审计修复：手写 upsert SQL 绕过 MP 自动发号，id 必须显式生成（PK NOT NULL）
        FeRsvStatSnapshot s = new FeRsvStatSnapshot()
                .setId(IdWorker.getId())
                .setSnapshotDate(date)
                .setPeriod(period)
                .setDeptId(deptId == null ? 0L : deptId)
                .setSceneId(0L)
                .setServiceId(serviceId == null ? 0L : serviceId)
                .setBizForm("booking")
                .setMetricKey(metricKey)
                .setMetricValue("{\"v\":" + value + "}")
                .setRefreshTime(now);
        snapshotRepository.upsert(s);
    }
}

package org.flowengine.reservation.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.api.vo.BiPanelVO;
import org.flowengine.reservation.domain.entity.FeRsvBiPanel;
import org.flowengine.reservation.domain.entity.FeRsvStatSnapshot;
import org.flowengine.reservation.domain.repository.FeRsvBiPanelRepository;
import org.flowengine.reservation.domain.repository.FeRsvStatSnapshotRepository;
import org.flowengine.reservation.domain.util.StatMetricValueParser;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * BI 大屏查询应用服务。
 * 20261007-chenweihua：P5。大屏只读快照表，不碰订单表——大屏 15 秒轮询一次，
 * 直查订单表会把业务库拖垮；快照由定时任务预聚合，这里只做取数与拼装。
 *
 * <p>出参 {@link BiPanelVO} 与前端 {@code Api.Reservation.BiPanel} 逐字段对应，
 * 四段结构 kpis/trend/rank/alerts 勿改。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BiQueryApplicationService {

    private final FeRsvBiPanelRepository panelRepository;
    private final FeRsvStatSnapshotRepository snapshotRepository;

    /**
     * 取面板数据。
     *
     * @param panelCode 面板编码（前端 /reservation/bi-screen?panel= 传入）
     * @return 面板数据
     */
    public BiPanelVO panel(String panelCode) {
        FeRsvBiPanel panel = panelCode == null ? null : panelRepository.selectByCode(panelCode.trim());
        if (panel == null) {
            throw new ServiceException("BI 面板不存在或已停用：" + panelCode);
        }
        BiPanelVO vo = new BiPanelVO();
        vo.setPanelId(String.valueOf(panel.getId()));
        vo.setTitle(panel.getName());

        LocalDate today = LocalDate.now();
        LocalDate trendFrom = today.minusDays(13);
        // 20261007-chenweihua 审计修复：整个面板只查一次快照表。
        // 此前 buildKpis 里每个 KPI 各查「今天 + 昨天」两次（3×2=6 次），
        // 而 listByPeriod 返回的是区间内全部 metricKey 的行——同一批数据被反复取回又丢弃。
        // 大屏 15 秒轮询一次，9 次查询意味着每分钟 36 次查库，N+1 把
        // 「大屏不碰订单表」的设计收益全抵消了。
        // 趋势要 14 天、KPI 环比要昨天，区间取 [昨天, 今天] ∪ [14 天前, 今天] 的并集最省。
        LocalDate queryFrom = trendFrom;
        SnapshotIndex index = loadIndex(queryFrom, today);

        vo.setKpis(buildKpis(today, index));
        vo.setTrend(buildTrend(trendFrom, today, index));
        vo.setRank(buildRank(today, index));
        vo.setAlerts(buildAlerts(today, index));
        return vo;
    }

    // ------------------------------------------------------------------ 内部

    /**
     * 一次性取回区间内全部快照行，按 (日期, 指标, 服务) 建内存索引。
     *
     * <p>只取一次的原因：KPI 要全量行（serviceId=0）、趋势要全量行、
     * 排行要按服务行、预警要全量行 cancel_rate——四种口径全都来自这张表，
     * 分开查就是把同一批行反复搬 4~6 遍。
     */
    private SnapshotIndex loadIndex(LocalDate from, LocalDate to) {
        SnapshotIndex index = new SnapshotIndex();
        for (FeRsvStatSnapshot s : snapshotRepository.listByPeriod(from, to, "daily", null)) {
            index.add(s);
        }
        return index;
    }

    /** KPI：当日全量行 book/done/cancel_rate 三卡 */
    private List<BiPanelVO.Kpi> buildKpis(LocalDate date, SnapshotIndex index) {
        List<BiPanelVO.Kpi> kpis = new ArrayList<>();
        addKpi(kpis, date, index, "bookCount", "今日预约量", "单", "book_count");
        addKpi(kpis, date, index, "doneCount", "已完成", "单", "done_count");
        addKpi(kpis, date, index, "cancelRate", "取消率", "%", "cancel_rate");
        return kpis;
    }

    private void addKpi(List<BiPanelVO.Kpi> kpis, LocalDate date, SnapshotIndex index,
                        String key, String label, String unit, String metricKey) {
        Double v = index.total(date, metricKey);
        BiPanelVO.Kpi kpi = new BiPanelVO.Kpi();
        kpi.setKey(key);
        kpi.setLabel(label);
        // 审计修复：cancel_rate 在快照里存的是 0~1 的小数比率（见 StatSnapshotApplicationService#upsertRow），
        // 展示单位是 % 所以要乘 100。原先这里除以 100 且 extractV 用 (long) 截断，
        // 0.25 被截成 0 再除 100 —— 取消率恒为 0.00%
        //
        // 用 if/else 而不是嵌套三元：三元里 double 与 long 混算会被二进制数值提升
        // 统一成 double，计数类指标会变成 42.0 而不是 42，前端拿到非整数就自己四舍五入
        if ("cancel_rate".equals(metricKey)) {
            kpi.setValue(v == null ? 0d : round2(v * 100));
        } else {
            kpi.setValue(v == null ? 0L : v.longValue());
        }
        kpi.setUnit(unit);
        // trend：与昨日环比百分比，无昨日数据时不给
        Double prev = index.total(date.minusDays(1), metricKey);
        if (prev != null && prev > 0 && v != null) {
            kpi.setTrend(Math.round((v - prev) * 1000.0 / prev) / 10.0);
        }
        kpis.add(kpi);
    }

    /** 趋势：近 N 天逐日 book_count 全量行；缺数日期补 0，大屏折线不断线 */
    private List<BiPanelVO.TrendPoint> buildTrend(LocalDate from, LocalDate to, SnapshotIndex index) {
        List<BiPanelVO.TrendPoint> trend = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            BiPanelVO.TrendPoint p = new BiPanelVO.TrendPoint();
            p.setDate(d.toString());
            p.setValue(index.totalOrZero(d, "book_count"));
            trend.add(p);
        }
        return trend;
    }

    /** 排行：当日按服务的 book_count Top 10（降序），名称用服务 ID 占位 */
    private List<BiPanelVO.RankItem> buildRank(LocalDate date, SnapshotIndex index) {
        List<BiPanelVO.RankItem> rank = new ArrayList<>();
        index.byService(date, "book_count").entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .limit(10)
                .forEach(e -> {
                    BiPanelVO.RankItem item = new BiPanelVO.RankItem();
                    // 服务名称快照在订单表，BI 侧不回查业务表；后续 A3 提供服务名端口后替换
                    item.setName("服务 #" + e.getKey());
                    item.setValue(Math.round(e.getValue()));
                    rank.add(item);
                });
        return rank;
    }

    /**
     * 预警：取消率超20% warn、超 40% error，按部门行判。
     *
     * <p>审计修复：cancel_rate 快照存的是 0~1 小数比率，原代码除以 10000 把它当成万分比，
     * 结果所有部门的比率都远低于 0.2 阈值 —— <b>预警永远不会触发</b>。
     * deptId=0 的全量行也要跳过：那不是某个部门，预警文案会显示成「部门 #0」。
     */
    private List<BiPanelVO.Alert> buildAlerts(LocalDate date, SnapshotIndex index) {
        List<BiPanelVO.Alert> alerts = new ArrayList<>();
        for (Map.Entry<Long, Double> e : index.byDept(date, "cancel_rate").entrySet()) {
            if (e.getKey() == 0L) {
                continue;
            }
            double rate = e.getValue();
            if (rate < 0.2) {
                continue;
            }
            BiPanelVO.Alert a = new BiPanelVO.Alert();
            a.setLevel(rate >= 0.4 ? "error" : "warn");
            a.setText("部门 #" + e.getKey() + " 今日取消率 "
                    + Math.round(rate * 1000.0) / 10.0 + "%，超过"
                    + (rate >= 0.4 ? "严重" : "") + "预警阈值");
            a.setTime(date.toString());
            alerts.add(a);
        }
        return alerts;
    }

    /**
     * 快照行的内存索引。
     *
     * <p>三个维度分桶存，<b>不混在一张 Map 里</b>：混在一起时全量行（dept=0）与
     * 部门行（dept=100）会共享key 空间，「取全量合计」和「按部门取」必然有一个
     * 要靠 if过滤，既慢又容易写反。
     *
     * <p>数据量按「天数 × 部门数 × 服务数 × 指标数」估，大屏 14 天窗口下通常几百行，
     * 建索引的开销远小于多查 8 次库。
     */
    private static final class SnapshotIndex {

        /** 全量行合计：key = 日期|指标（只收 serviceId=0 的行） */
        private final Map<String, Double> totals = new HashMap<>();
        /** 按部门：key = 日期|指标|部门ID（只收 serviceId=0 的行） */
        private final Map<String, Double> deptAgg = new HashMap<>();
        /** 按服务：key = 日期|指标|服务ID（只收 serviceId!=0 的行） */
        private final Map<String, Double> serviceAgg = new HashMap<>();

        void add(FeRsvStatSnapshot s) {
            LocalDate date = s.getSnapshotDate();
            if (date == null || s.getMetricKey() == null) {
                return;
            }
            // 审计修复：值类型必须是 Double。cancel_rate 是0~1 的小数比率，
            // 用 long 承接会把 0.25 截断成 0，取消率类指标全部归零
            double v = StatMetricValueParser.parse(s.getMetricValue());
            long serviceId = s.getServiceId() == null ? 0L : s.getServiceId();
            long deptId = s.getDeptId() == null ? 0L : s.getDeptId();
            String prefix = date + "|" + s.getMetricKey() + "|";
            if (serviceId == 0L) {
                totals.merge(date + "|" + s.getMetricKey(), v, Double::sum);
                deptAgg.merge(prefix + deptId, v, Double::sum);
            } else {
                serviceAgg.merge(prefix + serviceId, v, Double::sum);
            }
        }

        /** 全量合计；无数据返回 null（区别于 0：KPI 环比不展示） */
        Double total(LocalDate date, String metricKey) {
            return totals.get(date + "|" + metricKey);
        }

        long totalOrZero(LocalDate date, String metricKey) {
            Double v = total(date, metricKey);
            return v == null ? 0L : Math.round(v);
        }

        /** 按服务聚合（仅服务维度行，不含全量行） */
        Map<Long, Double> byService(LocalDate date, String metricKey) {
            return slice(serviceAgg, date, metricKey);
        }

        /** 按部门聚合（仅部门汇总行，不含服务细分行） */
        Map<Long, Double> byDept(LocalDate date, String metricKey) {
            return slice(deptAgg, date, metricKey);
        }

        /** 按「日期|指标|」前缀切出尾部的 ID→值 */
        private Map<Long, Double> slice(Map<String, Double> source, LocalDate date, String metricKey) {
            String prefix = date + "|" + metricKey + "|";
            Map<Long, Double> result = new HashMap<>();
            source.forEach((k, v) -> {
                if (k.startsWith(prefix)) {
                    result.put(Long.parseLong(k.substring(prefix.length())), v);
                }
            });
            return result;
        }
    }

    /** 保留两位小数，避免大屏上出现 33.333333333333336 这类浮点尾巴 */
    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}

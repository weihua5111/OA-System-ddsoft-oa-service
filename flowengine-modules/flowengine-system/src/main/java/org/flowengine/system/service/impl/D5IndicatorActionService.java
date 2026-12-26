package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.IndIndicator;
import org.flowengine.system.domain.IndLineageEdge;
import org.flowengine.system.domain.IndOpsIngest;
import org.flowengine.system.domain.IndSeriesValue;
import org.flowengine.system.mapper.IndIndicatorMapper;
import org.flowengine.system.mapper.IndLineageEdgeMapper;
import org.flowengine.system.mapper.IndOpsIngestMapper;
import org.flowengine.system.mapper.IndSeriesValueMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 指标域 D5 Action 语义：
 * 口径检索、血缘与异常归因基于真实指标字典和时序值计算，治理与采集重试写真实状态与 Outbox。
 */
@Service
@RequiredArgsConstructor
public class D5IndicatorActionService {

    private static final String ACTION_GOVERN = "d50401.indicator.govern";
    private static final String ACTION_RETRY = "d50402.indicator.ops.retry";
    private static final Set<String> INDICATOR_STATUSES = Set.of("启用", "停用");
    private static final Set<String> DOWNSTREAM_RELS = Set.of("衍生", "消费");

    private final D5ActionSupport support;
    private final IndIndicatorMapper indicatorMapper;
    private final IndLineageEdgeMapper lineageMapper;
    private final IndSeriesValueMapper seriesMapper;
    private final IndOpsIngestMapper ingestMapper;

    public Map<String, Object> queryIndicators(String keyword, String domain, String status) {
        String tenantId = support.requirePermission("indicator:indicator:list");
        List<IndIndicator> rows = indicatorMapper.selectList(new LambdaQueryWrapper<IndIndicator>()
                .eq(IndIndicator::getTenantId, tenantId)
                .eq(IndIndicator::getDelFlag, "0")
                .eq(domain != null && !domain.isBlank(), IndIndicator::getDomain, domain)
                .eq(status != null && !status.isBlank(), IndIndicator::getStatus, status)
                .and(keyword != null && !keyword.isBlank(), w -> w.like(IndIndicator::getName, keyword)
                        .or().like(IndIndicator::getCode, keyword)
                        .or().like(IndIndicator::getDefinition, keyword))
                .orderByAsc(IndIndicator::getSortNo));
        Map<String, Integer> byDomain = new LinkedHashMap<>();
        for (IndIndicator row : rows) {
            byDomain.merge(row.getDomain(), 1, Integer::sum);
        }
        Map<String, Object> out = D5ActionSupport.result(rows);
        out.put("byDomain", byDomain);
        return out;
    }

    public Map<String, Object> queryIndicatorLineage(String indicatorId, String direction) {
        String tenantId = support.requirePermission("indicator:lineage:query");
        String id = support.requireText(indicatorId, "indicatorId", "D5_INDICATOR_ID_REQUIRED");
        String dir = direction == null || direction.isBlank() ? "ALL" : direction.trim().toUpperCase();
        List<IndLineageEdge> all = lineageMapper.selectList(new LambdaQueryWrapper<IndLineageEdge>()
                .eq(IndLineageEdge::getTenantId, tenantId)
                .eq(IndLineageEdge::getIndicatorId, id));
        List<IndLineageEdge> upstream = all.stream().filter(e -> "来源".equals(e.getRel())).toList();
        List<IndLineageEdge> downstream = all.stream().filter(e -> DOWNSTREAM_RELS.contains(e.getRel())).toList();
        List<IndLineageEdge> selected = switch (dir) {
            case "UPSTREAM", "上游" -> upstream;
            case "DOWNSTREAM", "下游" -> downstream;
            case "ALL", "全部" -> all;
            default -> throw new ServiceException("[D5_LINEAGE_DIRECTION_INVALID] 血缘方向非法: " + direction);
        };
        Map<String, Object> out = D5ActionSupport.result(selected);
        out.put("indicatorId", id);
        out.put("direction", dir);
        out.put("upstream", upstream);
        out.put("downstream", downstream);
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> governIndicator(String indicatorId, String status, String caliber, String requestKey) {
        String tenantId = support.requirePermission("indicator:indicator:edit");
        String id = support.requireText(indicatorId, "indicatorId", "D5_INDICATOR_ID_REQUIRED");
        String key = support.requireRequestKey(requestKey);
        if (status != null && !status.isBlank() && !INDICATOR_STATUSES.contains(status)) {
            throw new ServiceException("[D5_INDICATOR_STATUS_INVALID] 指标状态非法: " + status);
        }
        IndIndicator row = requireIndicator(tenantId, id);
        if (support.alreadyExecuted(ACTION_GOVERN, tenantId, key)) {
            return governResult(row, caliber, key, true);
        }
        if (status != null && !status.isBlank()) {
            row.setStatus(status);
        }
        if (caliber != null && !caliber.isBlank()) {
            row.setDefinition(caliber.trim());
        }
        row.setVersion(row.getVersion() == null ? 1 : row.getVersion() + 1);
        row.setUpdateBy(support.actorId());
        row.setUpdateTime(LocalDateTime.now());
        indicatorMapper.updateById(row);
        support.appendEvent("D5IndicatorGoverned", "D5Indicator", id, tenantId, key,
                Map.of("status", row.getStatus(), "caliber", caliber == null ? "" : caliber,
                        "version", row.getVersion()));
        return governResult(row, caliber, key, false);
    }

    private Map<String, Object> governResult(IndIndicator row, String caliber, String key, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("id", row.getId());
        out.put("status", row.getStatus());
        out.put("caliber", caliber == null ? row.getDefinition() : caliber);
        out.put("version", row.getVersion());
        out.put("requestKey", key);
        out.put("idempotent", idempotent);
        return out;
    }

    public Map<String, Object> askIndicator(String question, String keyword) {
        String tenantId = support.requirePermission("indicator:indicator:query");
        String ask = support.requireText(question, "question", "D5_INDICATOR_QUESTION_REQUIRED");
        String term = keyword == null || keyword.isBlank() ? extractTerm(tenantId, ask) : keyword.trim();
        List<IndIndicator> indicators = indicatorMapper.selectList(new LambdaQueryWrapper<IndIndicator>()
                .eq(IndIndicator::getTenantId, tenantId).eq(IndIndicator::getDelFlag, "0")
                .and(term != null, w -> w.like(IndIndicator::getName, term)
                        .or().like(IndIndicator::getCode, term)
                        .or().like(IndIndicator::getDefinition, term))
                .orderByAsc(IndIndicator::getSortNo));
        List<IndLineageEdge> edges = lineageMapper.selectList(new LambdaQueryWrapper<IndLineageEdge>()
                .eq(IndLineageEdge::getTenantId, tenantId).eq(IndLineageEdge::getRel, "来源"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (IndIndicator indicator : indicators) {
            Map<String, Object> row = D5ActionSupport.map();
            row.put("indicator", indicator);
            row.put("sourceTrace", edges.stream().filter(e -> indicator.getId().equals(e.getIndicatorId())).toList());
            rows.add(row);
        }
        Map<String, Object> out = D5ActionSupport.result(rows);
        out.put("question", ask);
        out.put("keyword", term);
        return out;
    }

    private String extractTerm(String tenantId, String question) {
        List<IndIndicator> all = indicatorMapper.selectList(new LambdaQueryWrapper<IndIndicator>()
                .eq(IndIndicator::getTenantId, tenantId).eq(IndIndicator::getDelFlag, "0"));
        for (IndIndicator row : all) {
            if (row.getName() != null && question.contains(row.getName())) {
                return row.getName();
            }
            if (row.getCode() != null && question.toUpperCase().contains(row.getCode().toUpperCase())) {
                return row.getCode();
            }
        }
        return null;
    }

    public Map<String, Object> detectIndicatorAnomaly(String indicatorId, Integer statYear,
                                                      Integer monthNo, BigDecimal threshold) {
        String tenantId = support.requirePermission("indicator:indicator:query");
        int year = statYear == null ? LocalDate.now().getYear() : statYear;
        // 阈值口径与 POST /api/analysis/anomaly 保持一致：百分比（默认 10 表示 10%），
        // 避免同一能力两条入口对同一入参给出相反结论。
        BigDecimal limit = threshold == null ? new BigDecimal("10") : threshold;
        if (limit.compareTo(BigDecimal.ZERO) <= 0 || limit.compareTo(new BigDecimal("1000")) > 0) {
            throw new ServiceException("[D5_ANOMALY_THRESHOLD_INVALID] 异常阈值必须在 (0, 1000] 百分比区间内");
        }
        List<IndSeriesValue> yearRows = seriesMapper.selectList(new LambdaQueryWrapper<IndSeriesValue>()
                .eq(IndSeriesValue::getTenantId, tenantId).eq(IndSeriesValue::getStatYear, year));
        int month = monthNo == null ? yearRows.stream().mapToInt(IndSeriesValue::getMonthNo)
                .max().orElse(LocalDate.now().getMonthValue()) : monthNo;
        Map<Integer, Map<String, IndSeriesValue>> byMonth = new LinkedHashMap<>();
        for (IndSeriesValue row : yearRows) {
            byMonth.computeIfAbsent(row.getMonthNo(), k -> new LinkedHashMap<>())
                    .put(row.getIndicatorId(), row);
        }
        Map<String, IndSeriesValue> currentMonth = byMonth.getOrDefault(month, Map.of());
        Map<String, IndSeriesValue> previousMonth = byMonth.getOrDefault(month - 1, Map.of());
        List<IndSeriesValue> targets = currentMonth.values().stream()
                .filter(r -> indicatorId == null || indicatorId.isBlank() || indicatorId.equals(r.getIndicatorId()))
                .toList();
        List<Map<String, Object>> anomalies = new ArrayList<>();
        for (IndSeriesValue current : targets) {
            Map<String, Object> anomaly = anomalyRow(tenantId, current, previousMonth, currentMonth, limit);
            if (anomaly != null) {
                anomalies.add(anomaly);
            }
        }
        Map<String, Object> out = D5ActionSupport.result(anomalies);
        out.put("statYear", year);
        out.put("monthNo", month);
        out.put("threshold", limit);
        out.put("analyzed", targets.size());
        out.put("indicatorId", indicatorId);
        return out;
    }

    private Map<String, Object> anomalyRow(String tenantId, IndSeriesValue current,
                                           Map<String, IndSeriesValue> previousMonth,
                                           Map<String, IndSeriesValue> currentMonth, BigDecimal limit) {
        BigDecimal value = nvl(current.getTyValue());
        IndSeriesValue prev = previousMonth.get(current.getIndicatorId());
        BigDecimal mom = change(value, prev == null ? null : prev.getTyValue());
        BigDecimal yoy = change(value, current.getLyValue());
        BigDecimal plan = change(value, current.getPlanValue());
        BigDecimal peak = mom.abs().max(yoy.abs()).max(plan.abs());
        // 入参阈值是百分比，偏差比率需换算成百分比后再比较
        BigDecimal peakPercent = peak.multiply(BigDecimal.valueOf(100));
        if (peakPercent.compareTo(limit) < 0) {
            return null;
        }
        Map<String, Object> out = D5ActionSupport.map();
        out.put("indicatorId", current.getIndicatorId());
        out.put("orgId", current.getOrgId());
        out.put("statYear", current.getStatYear());
        out.put("monthNo", current.getMonthNo());
        out.put("value", value);
        out.put("momRate", mom);
        out.put("yoyRate", yoy);
        out.put("planDeviation", plan);
        out.put("severity", peak);
        out.put("attribution", attribute(tenantId, current.getIndicatorId(), previousMonth, currentMonth));
        return out;
    }

    private List<Map<String, Object>> attribute(String tenantId, String indicatorId,
                                                Map<String, IndSeriesValue> previousMonth,
                                                Map<String, IndSeriesValue> currentMonth) {
        List<IndLineageEdge> edges = lineageMapper.selectList(new LambdaQueryWrapper<IndLineageEdge>()
                .eq(IndLineageEdge::getTenantId, tenantId)
                .and(w -> w.eq(IndLineageEdge::getFromId, indicatorId)
                        .or().eq(IndLineageEdge::getToId, indicatorId)));
        List<Map<String, Object>> causes = new ArrayList<>();
        for (IndLineageEdge edge : edges) {
            String peer = indicatorId.equals(edge.getFromId()) ? edge.getToId() : edge.getFromId();
            IndSeriesValue curr = currentMonth.get(peer);
            IndSeriesValue prev = previousMonth.get(peer);
            if (curr == null || curr.getTyValue() == null) {
                continue;
            }
            Map<String, Object> cause = D5ActionSupport.map();
            cause.put("relatedId", peer);
            cause.put("relation", edge.getRel());
            cause.put("label", edge.getLabel());
            cause.put("momRate", change(curr.getTyValue(), prev == null ? null : prev.getTyValue()));
            causes.add(cause);
        }
        causes.sort(Comparator.comparing(c -> ((BigDecimal) c.get("momRate")).abs(), Comparator.reverseOrder()));
        return causes;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> retryIngest(Long ingestId, String requestKey) {
        String tenantId = support.requirePermission("indicator:realtime:ingest");
        Long id = support.requireId(ingestId, "ingestId", "D5_INGEST_ID_REQUIRED");
        String key = support.requireRequestKey(requestKey);
        IndOpsIngest row = ingestMapper.selectById(id);
        if (row == null || !tenantId.equals(row.getTenantId())) {
            throw new ServiceException("[D5_INGEST_NOT_FOUND] 采集任务不存在或跨租户: " + id);
        }
        if (support.alreadyExecuted(ACTION_RETRY, tenantId, key)) {
            return ingestResult(row, row.getStatus(), key, true);
        }
        if ("重试中".equals(row.getStatus())) {
            throw new ServiceException("[D5_INGEST_IN_FLIGHT] 采集任务正在重试中");
        }
        String previousStatus = row.getStatus();
        row.setStatus("重试中");
        ingestMapper.updateById(row);
        support.appendEvent("D5IndicatorIngestRetried", "D5IndicatorOpsIngest", String.valueOf(id), tenantId, key,
                Map.of("system", row.getSystem() == null ? "" : row.getSystem(),
                        "previousStatus", previousStatus == null ? "" : previousStatus, "status", "重试中"));
        return ingestResult(row, previousStatus, key, false);
    }

    private Map<String, Object> ingestResult(IndOpsIngest row, String previousStatus,
                                             String key, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("id", row.getId());
        out.put("system", row.getSystem());
        out.put("previousStatus", previousStatus);
        out.put("status", row.getStatus());
        out.put("requestKey", key);
        out.put("idempotent", idempotent);
        return out;
    }

    private IndIndicator requireIndicator(String tenantId, String id) {
        IndIndicator row = indicatorMapper.selectById(id);
        if (row == null || !tenantId.equals(row.getTenantId()) || !"0".equals(row.getDelFlag())) {
            throw new ServiceException("[D5_INDICATOR_NOT_FOUND] 指标不存在或跨租户: " + id);
        }
        return row;
    }

    private static BigDecimal change(BigDecimal current, BigDecimal base) {
        if (current == null || base == null || base.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return current.subtract(base).divide(base.abs(), 4, RoundingMode.HALF_UP);
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}

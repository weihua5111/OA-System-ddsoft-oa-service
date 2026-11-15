package org.flowengine.indicator.application.service;

import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.indicator.application.support.IndCacheSupport;
import org.flowengine.indicator.domain.calc.IndCalculator;
import org.flowengine.indicator.domain.model.IndAnomaly;
import org.flowengine.indicator.domain.model.IndBenchmarkRow;
import org.flowengine.indicator.domain.model.IndCaliber;
import org.flowengine.indicator.domain.model.IndCompose;
import org.flowengine.indicator.domain.model.IndComposeItem;
import org.flowengine.indicator.domain.model.IndComposeRow;
import org.flowengine.indicator.domain.model.IndDerive;
import org.flowengine.indicator.domain.model.IndIndicator;
import org.flowengine.indicator.domain.model.IndIndicatorRow;
import org.flowengine.indicator.domain.model.IndMonthSeries;
import org.flowengine.indicator.domain.model.IndOrgFlat;
import org.flowengine.indicator.domain.model.IndPage;
import org.flowengine.indicator.domain.model.IndQuery;
import org.flowengine.indicator.domain.model.IndSupervision;
import org.flowengine.indicator.domain.model.IndTargetRow;
import org.flowengine.indicator.domain.model.IndTrendSeries;
import org.flowengine.indicator.domain.model.IndUnitAgg;
import org.flowengine.indicator.domain.model.IndUnitValue;
import org.flowengine.indicator.domain.repository.IndCaliberRepository;
import org.flowengine.indicator.domain.repository.IndComposeRepository;
import org.flowengine.indicator.domain.repository.IndIndicatorRepository;
import org.flowengine.indicator.domain.repository.IndOrgRepository;
import org.flowengine.indicator.domain.repository.IndSeriesRepository;
import org.flowengine.indicator.domain.repository.IndUnitValueRepository;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.PropertyAccessorFactory;
import org.springframework.stereotype.Service;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 20261115-chenweihua
 * 指标基础读应用服务（B1：列表/详情/序列/单位/构成）。
 * 只注入 Repository 端口（规范 §5.4：出现任何 *Mapper 字段即违规）。
 * 派生值/趋势/灯色全部读时现算（IndCalculator 纯静态算法），
 * 口径与前端演示层逐行对拍（任务书 §9.2）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IndicatorQueryService {

    private final IndIndicatorRepository indicatorRepository;
    private final IndCaliberRepository caliberRepository;
    private final IndSeriesRepository seriesRepository;
    private final IndOrgRepository orgRepository;
    private final IndUnitValueRepository unitValueRepository;
    private final IndComposeRepository composeRepository;
    private final IndCacheSupport cacheSupport;

    private static final String HQ_ORG = "HQ";

    /** 单位明细缓存的反序列化类型（泛型集合须 TypeReference） */
    private static final TypeReference<List<IndUnitValue>> UNIT_LIST_TYPE = new TypeReference<>() {
    };

    /** 指标列表（契约 indicators：Paged<IndicatorRow>） */
    public IndPage<IndIndicatorRow> pageIndicators(IndQuery query) {
        IndPage<IndIndicator> page = indicatorRepository.findPage(query);
        List<IndIndicator> list = page.getList();
        long total = page.getTotal();
        boolean hasSort = StringUtils.isNotBlank(query.getSort());
        if (hasSort) {
            list = sortByField(list, query.getSort(), "desc".equals(query.getOrder()));
            // 有 sort 时仓储带上限取回全量，分页切片在这里做（排序口径无法用 SQL 表达）
            if (query.getPage() != null && query.getPageSize() != null
                && query.getPage() > 0 && query.getPageSize() > 0) {
                int start = (query.getPage() - 1) * query.getPageSize();
                int end = Math.min(start + query.getPageSize(), list.size());
                list = start < list.size() ? list.subList(start, end) : List.of();
            }
        }
        return IndPage.of(toRows(list), total);
    }

    /** 指标详情（契约 indicatorDetail：IndicatorRow） */
    public IndIndicatorRow detail(String id) {
        IndIndicator ind = mustIndicator(id);
        return toRows(List.of(ind)).get(0);
    }

    /** 趋势序列（契约 indicatorSeries：TrendSeries，12 槽保留尾部 null）。cache-aside，写后主动失效 */
    public IndTrendSeries series(String id) {
        IndIndicator ind = mustIndicator(id);
        String key = IndCacheSupport.seriesKey(id);
        IndTrendSeries cached = cacheSupport.get(key, IndTrendSeries.class);
        if (cached != null) {
            return cached;
        }
        IndMonthSeries s = seriesRepository.findLatest(id);
        IndTrendSeries result = IndCalculator.seriesData(ind, s != null ? s : emptySeries());
        cacheSupport.put(key, result);
        return result;
    }

    /**
     * 单位口径（契约 indicatorUnits：UnitValueRow[]）。
     * unitId 缺省/HQ → 二级单位（HQ 的直接子节点）；否则下钻到该单位的子节点。
     * cur/cum 来自 ind_unit_value 聚合表，yoy/yearRate/level 读时现算。
     */
    public List<IndUnitValue> units(String id, String unitId) {
        IndIndicator ind = mustIndicator(id);
        String key = IndCacheSupport.unitsKey(id, unitId);
        List<IndUnitValue> cached = cacheSupport.get(key, UNIT_LIST_TYPE);
        if (cached != null) {
            return cached;
        }
        List<IndUnitValue> rows = computeUnits(id, unitId, ind);
        cacheSupport.put(key, rows);
        return rows;
    }

    /** 单位明细现算（缓存 miss 时回源） */
    private List<IndUnitValue> computeUnits(String id, String unitId, IndIndicator ind) {
        List<IndOrgFlat> orgs = orgRepository.findAll();
        Map<String, List<IndOrgFlat>> childrenByParent = new HashMap<>();
        Map<String, IndOrgFlat> orgById = new HashMap<>();
        for (IndOrgFlat org : orgs) {
            orgById.put(org.getId(), org);
            if (StringUtils.isNotBlank(org.getParentId())) {
                childrenByParent.computeIfAbsent(org.getParentId(), k -> new ArrayList<>()).add(org);
            }
        }
        List<IndOrgFlat> unitOrgs;
        if (StringUtils.isNotBlank(unitId) && !HQ_ORG.equals(unitId) && orgById.containsKey(unitId)) {
            List<IndOrgFlat> children = childrenByParent.get(unitId);
            unitOrgs = children != null && !children.isEmpty() ? children : childrenByParent.getOrDefault(HQ_ORG, List.of());
        } else {
            unitOrgs = childrenByParent.getOrDefault(HQ_ORG, List.of());
        }
        Map<String, IndUnitAgg> aggByOrg = new HashMap<>();
        for (IndUnitAgg agg : unitValueRepository.findByIndicatorId(id)) {
            aggByOrg.put(agg.getOrgId(), agg);
        }
        List<IndUnitValue> rows = new ArrayList<>(unitOrgs.size());
        for (IndOrgFlat org : unitOrgs) {
            IndUnitAgg agg = aggByOrg.get(org.getId());
            double cur = agg != null ? agg.getCur() : 0;
            double cum = agg != null ? agg.getCum() : 0;
            double cumLast = agg != null ? agg.getCumLast() : 0;
            double planCum = agg != null ? agg.getPlanCum() : 0;
            double dev = planCum != 0 ? (cum - planCum) / planCum * 100 : 0;
            IndUnitValue row = new IndUnitValue();
            row.setUnitId(org.getId());
            row.setUnitName(org.getName());
            row.setCur(cur);
            row.setCum(cum);
            row.setYoy(IndCalculator.yoyOf(cum, cumLast, ind.getKind()));
            row.setYearRate(IndCalculator.round(IndCalculator.safeDiv(cum, planCum, 0) * 100, 1));
            row.setLevel(IndCalculator.devToLevel(dev, ind.getDir()));
            List<IndOrgFlat> children = childrenByParent.get(org.getId());
            row.setHasChildren(children != null && !children.isEmpty());
            rows.add(row);
        }
        return rows;
    }

    /**
     * 构成拆解（契约 indicatorCompose：ComposeData）。
     * 存储行按 composeType 分组取第一组（种子一指标一种构成）；
     * value = round(累计 × 占比, 2)，ratio 输出 ×100。
     */
    public IndCompose compose(String id) {
        IndIndicator ind = mustIndicator(id);
        IndMonthSeries s = seriesRepository.findLatest(id);
        IndDerive derive = IndCalculator.derive(ind, s != null ? s : emptySeries());
        List<IndComposeRow> rows = composeRepository.findByIndicatorId(id);
        Map<String, List<IndComposeRow>> byType = new LinkedHashMap<>();
        for (IndComposeRow row : rows) {
            byType.computeIfAbsent(row.getComposeType(), k -> new ArrayList<>()).add(row);
        }
        IndCompose compose = new IndCompose();
        List<IndComposeItem> items = new ArrayList<>();
        if (byType.isEmpty()) {
            compose.setType("单元组成");
            compose.setNote("按业务板块构成（优先级：单元>维度>因子）");
        } else {
            Map.Entry<String, List<IndComposeRow>> first = byType.entrySet().iterator().next();
            compose.setType(first.getKey());
            compose.setNote(first.getValue().get(0).getNote());
            for (IndComposeRow row : first.getValue()) {
                IndComposeItem item = new IndComposeItem();
                item.setName(row.getItemName());
                // ratio 库存百分比（52 表示 52%），value=累计×ratio/100，与 DDL 注释一致
                item.setValue(IndCalculator.round(derive.getCum() * row.getRatio() / 100, 2));
                item.setRatio(row.getRatio());
                items.add(item);
            }
        }
        compose.setItems(items);
        return compose;
    }

    /* ==================== 内部装配 ==================== */

    /**
     * 对标数据（契约 benchmark：BenchmarkRow[]）。
     * 取前 8 个指标（与演示层 INDICATORS.slice(0, 8) 一致）：
     * 对目标=当前累计 vs 目标；��历史=当前累计 vs 去年同期；��风险=当前累计 vs 风险线（目标×0.9）。
     */
    public List<IndBenchmarkRow> benchmark() {
        IndQuery query = new IndQuery();
        List<IndIndicator> indicators = indicatorRepository.findPage(query).getList();
        List<IndBenchmarkRow> rows = new ArrayList<>();
        int limit = Math.min(8, indicators.size());
        for (int i = 0; i < limit; i++) {
            IndIndicator ind = indicators.get(i);
            IndMonthSeries s = seriesRepository.findLatest(ind.getId());
            IndDerive derive = IndCalculator.derive(ind, s != null ? s : emptySeries());
            double target = ind.getTarget();
            // margin 的分母用未舍入的 target*0.9（与演示层 BENCHMARK 逐行一致），risk 展示值才舍入
            double riskRaw = target * 0.9;
            IndBenchmarkRow row = new IndBenchmarkRow();
            row.setIndicatorId(ind.getId());
            row.setIndicatorName(ind.getName());
            row.setUnit(ind.getUnit());
            IndBenchmarkRow.VsTarget vsTarget = new IndBenchmarkRow.VsTarget();
            vsTarget.setValue(derive.getCum());
            vsTarget.setTarget(target);
            vsTarget.setDev(target == 0 ? 0
                : IndCalculator.round((derive.getCum() - target) / target * 100, 2));
            row.setVsTarget(vsTarget);
            IndBenchmarkRow.VsHistory vsHistory = new IndBenchmarkRow.VsHistory();
            vsHistory.setValue(derive.getCum());
            vsHistory.setLast(derive.getCumLast());
            vsHistory.setYoy(derive.getYoy());
            row.setVsHistory(vsHistory);
            IndBenchmarkRow.VsRisk vsRisk = new IndBenchmarkRow.VsRisk();
            vsRisk.setValue(derive.getCum());
            vsRisk.setRisk(IndCalculator.round(riskRaw, 2));
            vsRisk.setMargin(riskRaw == 0 ? 0
                : IndCalculator.round((derive.getCum() - riskRaw) / riskRaw * 100, 2));
            row.setVsRisk(vsRisk);
            rows.add(row);
        }
        return rows;
    }

    /**
     * 目标行（契约 targets：TargetRow[]）。
     * plan 必须是<b>恰好 12 项</b>月度累计计划（前端按下标取 [0]/[5]/[11]）；
     * 序列缺失时补 12 个 0，保证下标取值不越界。
     */
    public List<IndTargetRow> targets() {
        List<IndIndicator> indicators = indicatorRepository.findAll();
        Map<String, IndMonthSeries> seriesMap =
            seriesRepository.findLatestByIndicatorIds(indicators.stream().map(IndIndicator::getId).toList());
        List<IndTargetRow> rows = new ArrayList<>(indicators.size());
        for (IndIndicator ind : indicators) {
            IndMonthSeries s = seriesMap.get(ind.getId());
            IndMonthSeries effective = s != null ? s : emptySeries();
            IndTargetRow row = new IndTargetRow();
            row.setIndicatorId(ind.getId());
            row.setName(ind.getName());
            row.setUnit(ind.getUnit());
            row.setTarget(ind.getTarget());
            List<Double> plan = effective.getPlan();
            row.setPlan(plan != null && plan.size() == 12 ? plan : twelveZeros());
            row.setCycle(ind.getCycle());
            row.setPrecision(ind.getPrecision());
            row.setKind(ind.getKind());
            row.setDir(ind.getDir());
            row.setDerive(IndCalculator.derive(ind, effective));
            rows.add(row);
        }
        return rows;
    }

    /** 12 个 0 的兜底计划 */
    private static List<Double> twelveZeros() {
        List<Double> zeros = new ArrayList<>(12);
        for (int i = 0; i < 12; i++) {
            zeros.add(0.0);
        }
        return zeros;
    }

    private IndIndicator mustIndicator(String id) {
        IndIndicator ind = indicatorRepository.findById(id);
        if (ind == null) {
            throw new ServiceException("指标不存在：" + (id != null ? id : ""), 404);
        }
        return ind;
    }

    /** 批量装配 IndicatorRow：口径与序列各一次取回，禁止逐指标 N+1 */
    private List<IndIndicatorRow> toRows(List<IndIndicator> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<String> ids = list.stream().map(IndIndicator::getId).toList();
        Map<String, List<IndCaliber>> calibers = caliberRepository.findByIndicatorIds(ids);
        Map<String, IndMonthSeries> series = seriesRepository.findLatestByIndicatorIds(ids);
        List<IndIndicatorRow> rows = new ArrayList<>(list.size());
        for (IndIndicator ind : list) {
            IndIndicatorRow row = new IndIndicatorRow();
            BeanUtils.copyProperties(ind, row);
            List<IndCaliber> cals = calibers.get(ind.getId());
            row.setCalibers(cals != null ? cals : new ArrayList<>());
            IndMonthSeries s = series.get(ind.getId());
            IndMonthSeries effective = s != null ? s : emptySeries();
            row.setMonth(effective);
            row.setDerive(IndCalculator.derive(ind, effective));
            rows.add(row);
        }
        return rows;
    }

    /** 无序列指标的兜底：去年 0、本年未出数、计划 0（派生值全 0，不出现 Infinity） */
    private static IndMonthSeries emptySeries() {
        IndMonthSeries s = new IndMonthSeries();
        List<Double> zeros = new ArrayList<>(12);
        List<Double> nulls = new ArrayList<>(12);
        for (int i = 0; i < 12; i += 1) {
            zeros.add(0.0);
            nulls.add(null);
        }
        s.setLastYear(zeros);
        s.setThisYear(nulls);
        s.setPlan(new ArrayList<>(zeros));
        return s;
    }

    /**
     * 内存排序（移植演示层 sorted）：双数字用减法，其余转字符串按 zh-CN 比较；
     * 字段缺失保持原序（稳定排序）。未知字段按空串处理，与演示层 undefined→'' 一致。
     */
    private static List<IndIndicator> sortByField(List<IndIndicator> list, String key, boolean desc) {
        Collator collator = Collator.getInstance(Locale.CHINA);
        int dir = desc ? -1 : 1;
        List<IndIndicator> sorted = new ArrayList<>(list);
        Comparator<IndIndicator> comparator = (a, b) -> {
            Object av = readProperty(a, key);
            Object bv = readProperty(b, key);
            if (av instanceof Number an && bv instanceof Number bn) {
                return Double.compare(an.doubleValue(), bn.doubleValue()) * dir;
            }
            String as = av != null ? String.valueOf(av) : "";
            String bs = bv != null ? String.valueOf(bv) : "";
            return collator.compare(as, bs) * dir;
        };
        sorted.sort(comparator);
        return sorted;
    }

    private static Object readProperty(IndIndicator ind, String key) {
        try {
            BeanWrapper wrapper = PropertyAccessorFactory.forBeanPropertyAccess(ind);
            return wrapper.isReadableProperty(key) ? wrapper.getPropertyValue(key) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
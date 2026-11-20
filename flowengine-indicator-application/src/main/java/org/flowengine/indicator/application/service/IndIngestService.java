package org.flowengine.indicator.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.indicator.application.support.IndAuditWriter;
import org.flowengine.indicator.application.support.IndCacheSupport;
import org.flowengine.indicator.domain.model.IndDeptStat;
import org.flowengine.indicator.domain.model.IndHomeSummary;
import org.flowengine.indicator.domain.model.IndRealtimeItem;
import org.flowengine.indicator.domain.model.IndUnitIngest;
import org.flowengine.indicator.domain.repository.IndOpsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 20261115-chenweihua
 * 采集链路写应用服务（实时接入阶段：实时值批量采集 ＋ 首页统计快照刷新）。
 * 区别于 21 个前端契约写端点（OpsWriteService/IndicatorWriteService/GovernanceWriteService）：
 * 这两个端点供采集链路/集成方推数，不是前端演示契约，故独立成服务保持契约写服务聚焦。
 *
 * <p>只注入 Repository 端口；校验手写 if＋ServiceException；事务内审计＋写后缓存失效。
 * 实时值无读缓存（OpsQueryService.realtime 直读库、SSE 同源每 5s 取数），采集后无需失效缓存，
 * 下一轮 SSE/轮询自然反映新值；首页快照走 HOME_KEY 缓存，刷新后必须 evictHomeCache
 * （失效由 IndCacheSupport 延迟到事务提交后执行，避免并发读回填旧值）。</p>
 *
 * <p>首页是企业级口径快照（全量指标库，DDL 注释明示），不是样例指标表 count——
 * 故刷新走 ind_home_stat 写入路径，而非从 ind_indicator 聚合（那会错成样例条数）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IndIngestService {

    private final IndOpsRepository opsRepository;
    private final IndCacheSupport cacheSupport;
    private final IndAuditWriter auditWriter;

    /** 单次采集批量上限（任务书 §7.2 高频写批量；防一次推数过大撑爆事务/审计快照） */
    private static final int MAX_BATCH = 500;

    /** curve 固定 24 点（契约 RealtimeItem.curve，与种子/前端绘图一致） */
    private static final int CURVE_POINTS = 24;

    /** value 列 numeric(18,4)：整数位 14 位，量程上限 1e14（取开区间避免边界溢出） */
    private static final double VALUE_LIMIT = 1e14;

    /**
     * 20261115-chenweihua yoy 列 numeric(9,4) 可表示最大值 99999.9999。
     * 为什么上限取 99999.9999 而不是 1e5：(99999.9999,1e5) 区间的值能通过旧校验，
     * 但 PG 按 4 位小数舍入后进位成 100000.0000 溢出（审计 L1）。上限值本身可精确表示须接受，
     * 故用 > 拒绝（而非 >=）：既保住合法最大值，又封死舍入进位带 [99999.99995,1e5)。
     */
    private static final double YOY_LIMIT = 99999.9999;

    /**
     * 批量采集实时值（按 id upsert）。新增 id 必须带名称（name 列 NOT NULL），
     * 更新可省略 name/unit/yoy/curve 保留原值；value 必填。返回 {count, ids}。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> ingestRealtime(List<IndRealtimeItem> items) {
        if (items == null || items.isEmpty()) {
            throw new ServiceException("采集数据不能为空", 400);
        }
        if (items.size() > MAX_BATCH) {
            throw new ServiceException("单次采集批量不能超过 " + MAX_BATCH + " 条", 400);
        }
        // 20261115-chenweihua 按本批 id 精确取既有行（主键 IN 单查），替代全表载入——
        // 任务书 §7.1 禁止接口里全表 SELECT（审计 M1）。既用于「新增须带名称」校验，
        // 也用于采集前快照（只取受影响行）。null 元素/空 id 先滤掉，合法性由下方校验统一拒绝。
        List<String> batchIds = items.stream()
            .filter(Objects::nonNull)
            .map(IndRealtimeItem::getId)
            .filter(Objects::nonNull)
            .toList();
        Map<String, IndRealtimeItem> existingMap = new HashMap<>();
        for (IndRealtimeItem existing : opsRepository.findRealtimeByIds(batchIds)) {
            existingMap.put(existing.getId(), existing);
        }
        Set<String> seen = new HashSet<>();
        List<String> ids = new ArrayList<>(items.size());
        for (IndRealtimeItem item : items) {
            validateRealtime(item, existingMap, seen);
            ids.add(item.getId());
        }
        List<IndRealtimeItem> beforeItems = new ArrayList<>();
        for (String id : ids) {
            IndRealtimeItem existing = existingMap.get(id);
            if (existing != null) {
                beforeItems.add(existing);
            }
        }
        String before = auditWriter.snapshot(beforeItems);
        opsRepository.upsertRealtime(items);
        // object_id 列 varchar(64)：单条用 id，批量用短标识（完整 ids 在 after 快照里）
        String objectId = ids.size() == 1 ? ids.get(0) : "batch(" + ids.size() + ")";
        auditWriter.write("实时值采集", "realtime", objectId, before, auditWriter.snapshot(items));
        Map<String, Object> result = new HashMap<>();
        result.put("count", items.size());
        result.put("ids", ids);
        return result;
    }

    /**
     * 刷新首页统计快照（企业级口径）。total/ingested 必填且 ingested≤total，
     * direct/manual/monitored 缺省兜底 0；rate/demoCount 按读侧口径补齐后返回有效汇总。
     * 20261115-chenweihua 追加嵌套内容校验（审计 L4）：deptStats/unitIngest 非负与包含关系。
     */
    @Transactional(rollbackFor = Exception.class)
    public IndHomeSummary refreshHomeStat(IndHomeSummary stat) {
        if (stat == null) {
            throw new ServiceException("首页统计内容不能为空", 400);
        }
        Integer total = stat.getTotal();
        Integer ingested = stat.getIngested();
        if (total == null || total < 0) {
            throw new ServiceException("指标总数须为非负整数", 400);
        }
        if (ingested == null || ingested < 0 || ingested > total) {
            throw new ServiceException("已接入数须在 0~指标总数之间", 400);
        }
        int direct = stat.getDirect() == null ? 0 : stat.getDirect();
        int manual = stat.getManual() == null ? 0 : stat.getManual();
        int monitored = stat.getMonitored() == null ? 0 : stat.getMonitored();
        if (direct < 0 || manual < 0 || monitored < 0) {
            throw new ServiceException("直采/人工/监测数须为非负整数", 400);
        }
        if (monitored > total) {
            throw new ServiceException("监测数不能超过指标总数", 400);
        }
        // 20261115-chenweihua 直采/人工都是已接入的子集（种子 908+247=1155），和不得超已接入；
        // 不强制相等——给其他接入来源留余地，也保住「缺省兜底 0」的既有契约
        if (direct + manual > ingested) {
            throw new ServiceException("直采与人工之和不能超过已接入数", 400);
        }
        validateDeptStats(stat.getDeptStats());
        validateUnitIngest(stat.getUnitIngest());
        stat.setDirect(direct);
        stat.setManual(manual);
        stat.setMonitored(monitored);
        IndHomeSummary before = opsRepository.findHomeStat();
        IndHomeSummary persisted = opsRepository.refreshHomeStat(stat);
        // rate/demoCount 与读侧 OpsQueryService.homeSummary 同口径：写响应直接给有效汇总，免调用方再 GET
        double rate = persisted.getTotal() == null || persisted.getTotal() == 0
            ? 0
            : Math.round(persisted.getIngested() * 10000.0 / persisted.getTotal()) / 100.0;
        persisted.setRate(rate);
        persisted.setDemoCount(0);
        auditWriter.write("刷新首页统计", "homeStat", "1", before, persisted);
        cacheSupport.evictHomeCache();
        return persisted;
    }

    /* ==================== 内部校验 ==================== */

    private void validateRealtime(IndRealtimeItem item, Map<String, IndRealtimeItem> existingMap, Set<String> seen) {
        if (item == null) {
            throw new ServiceException("采集项不能为空", 400);
        }
        String id = item.getId();
        if (StringUtils.isBlank(id)) {
            throw new ServiceException("实时值 id 不能为空", 400);
        }
        if (id.length() > 32) {
            throw new ServiceException("实时值 id 长度不能超过 32：" + id, 400);
        }
        if (!seen.add(id)) {
            throw new ServiceException("采集批量内 id 重复：" + id, 400);
        }
        Double value = item.getValue();
        if (value == null) {
            throw new ServiceException("实时值 value 不能为空：" + id, 400);
        }
        if (!Double.isFinite(value) || Math.abs(value) >= VALUE_LIMIT) {
            throw new ServiceException("实时值 value 超出量程：" + id, 400);
        }
        if (item.getYoy() != null && (!Double.isFinite(item.getYoy()) || Math.abs(item.getYoy()) > YOY_LIMIT)) {
            throw new ServiceException("实时值 yoy 超出量程：" + id, 400);
        }
        if (!existingMap.containsKey(id) && StringUtils.isBlank(item.getName())) {
            throw new ServiceException("新增实时值必须提供名称：" + id, 400);
        }
        // 20261115-chenweihua 更新时 name="" 会把既有名称清空（NOT NULL 列允许空串，审计 L2）——空白视同非法输入
        if (item.getName() != null && StringUtils.isBlank(item.getName())) {
            throw new ServiceException("实时值名称不能为空白：" + id, 400);
        }
        if (item.getName() != null && item.getName().length() > 64) {
            throw new ServiceException("实时值名称长度不能超过 64：" + id, 400);
        }
        if (item.getUnit() != null && item.getUnit().length() > 16) {
            throw new ServiceException("实时值单位长度不能超过 16：" + id, 400);
        }
        List<Double> curve = item.getCurve();
        if (curve != null) {
            if (curve.size() != CURVE_POINTS) {
                throw new ServiceException("实时值 curve 须为 " + CURVE_POINTS + " 点序列：" + id, 400);
            }
            for (Double point : curve) {
                if (point == null || !Double.isFinite(point)) {
                    throw new ServiceException("实时值 curve 含非法数值：" + id, 400);
                }
            }
        }
    }

    /**
     * 20261115-chenweihua deptStats 嵌套校验（审计 L4：负数/空白部门名曾被原样接受）。
     * 为什么不校验 ingested≤monitored：种子部门行 ingested(247)>monitored(62)，
     * 两者是不同口径（出数指标数 vs 监测指标数），强加包含关系会误拒合法数据。
     */
    private void validateDeptStats(List<IndDeptStat> deptStats) {
        if (deptStats == null) {
            return;
        }
        for (IndDeptStat dept : deptStats) {
            if (dept == null) {
                throw new ServiceException("部门统计项不能为空", 400);
            }
            if (StringUtils.isBlank(dept.getDept())) {
                throw new ServiceException("部门统计部门名称不能为空", 400);
            }
            if (dept.getDept().length() > 64) {
                throw new ServiceException("部门统计部门名称长度不能超过 64：" + dept.getDept(), 400);
            }
            requireNonNegative(dept.getWarn(), "部门统计预警数");
            requireNonNegative(dept.getWatch(), "部门统计关注数");
            requireNonNegative(dept.getIngested(), "部门统计出数数");
            requireNonNegative(dept.getMonitored(), "部门统计监测数");
            requireNonNegative(dept.getQualityRed(), "部门统计质量红灯数");
            requireNonNegative(dept.getQualityYellow(), "部门统计质量黄灯数");
        }
    }

    /** 20261115-chenweihua unitIngest 嵌套校验（审计 L4）：total/ingested 必填、ingested≤total、direct≤ingested、rate 0~100 */
    private void validateUnitIngest(List<IndUnitIngest> unitIngest) {
        if (unitIngest == null) {
            return;
        }
        for (IndUnitIngest unit : unitIngest) {
            if (unit == null) {
                throw new ServiceException("单位出数统计项不能为空", 400);
            }
            if (StringUtils.isBlank(unit.getUnitId())) {
                throw new ServiceException("单位出数统计 unitId 不能为空", 400);
            }
            if (unit.getUnitId().length() > 32) {
                throw new ServiceException("单位出数统计 unitId 长度不能超过 32：" + unit.getUnitId(), 400);
            }
            if (StringUtils.isBlank(unit.getUnitName())) {
                throw new ServiceException("单位出数统计单位名称不能为空：" + unit.getUnitId(), 400);
            }
            if (unit.getUnitName().length() > 64) {
                throw new ServiceException("单位出数统计单位名称长度不能超过 64：" + unit.getUnitId(), 400);
            }
            if (unit.getTotal() == null || unit.getTotal() < 0) {
                throw new ServiceException("单位出数统计总数须为非负整数：" + unit.getUnitId(), 400);
            }
            if (unit.getIngested() == null || unit.getIngested() < 0 || unit.getIngested() > unit.getTotal()) {
                throw new ServiceException("单位出数统计已接入数须在 0~总数之间：" + unit.getUnitId(), 400);
            }
            if (unit.getDirect() != null && (unit.getDirect() < 0 || unit.getDirect() > unit.getIngested())) {
                throw new ServiceException("单位出数统计直采数须在 0~已接入数之间：" + unit.getUnitId(), 400);
            }
            if (unit.getRate() != null && (!Double.isFinite(unit.getRate()) || unit.getRate() < 0 || unit.getRate() > 100)) {
                throw new ServiceException("单位出数统计出数率须在 0~100 之间：" + unit.getUnitId(), 400);
            }
        }
    }

    private void requireNonNegative(Integer value, String label) {
        if (value != null && value < 0) {
            throw new ServiceException(label + "须为非负整数", 400);
        }
    }
}
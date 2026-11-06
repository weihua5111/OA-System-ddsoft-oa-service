package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.SysContractInfo;
import org.flowengine.admin.domain.model.business.entity.SysContractRisk;
import org.flowengine.admin.domain.model.business.entity.SysContractRiskCase;
import org.flowengine.admin.domain.model.business.entity.SysContractRiskRule;
import org.flowengine.admin.domain.model.business.repository.SysContractRepository;
import org.flowengine.admin.domain.model.business.repository.SysContractRiskRepository;
import org.flowengine.admin.infrastructure.business.mapper.SysContractRiskAggRow;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 合同风险应用服务（Tab9 风险预警）
 *
 * <p>20261106-chenweihua 三件事在本类做（同 {@link SysContractSubAppService} 分层约定）：</p>
 * <ul>
 *   <li><b>码值翻译</b>：categoryName / levelName / statusName 由字典现算，中文映射只在
 *       这一处维护，前端列表不再各写一份。</li>
 *   <li><b>等级推导（唯一来源）</b>：level = probability × impact 后按阈值 20/15/10 定级。
 *       <b>只允许服务端算</b> —— 前端表单里的等级选择框是提交前预估用的，落库一律以本类
 *       {@link #deriveLevel(int)} 结果为准，不采信前端传值，杜绝前后端两处阈值漂移。</li>
 *   <li><b>scan 自动识别</b>：拿规则 + 合同实际数据（到期 / 逾期 / 收付差额）比对出候选风险，
 *       返回给前端确认；确认后走 {@code POST /risk} 落库，scan 本身不写库。</li>
 * </ul>
 */
@Service
public class SysContractRiskAppService {

    /** 等级阈值（与需求书口径一致，只此一处维护） */
    private static final int LEVEL_EXTREME_THRESHOLD = 20;

    private static final int LEVEL_HIGH_THRESHOLD = 15;

    private static final int LEVEL_MEDIUM_THRESHOLD = 10;

    /** 类别中文名 */
    private static final Map<String, String> CATEGORY_NAMES = Map.of(
        "amount", "金额风险", "deadline", "期限风险",
        "compliance", "合规风险", "performance", "履约风险", "credit", "信用风险");

    /** 等级中文名 */
    private static final Map<String, String> LEVEL_NAMES = Map.of(
        "low", "低", "medium", "中", "high", "高", "extreme", "极高");

    /** 状态中文名 */
    private static final Map<String, String> STATUS_NAMES = Map.of(
        "pending", "待处理", "handling", "处理中",
        "assessed", "已评估", "resolved", "已解决", "closed", "已关闭");

    /** 合法类别 */
    private static final Map<String, String> CATEGORIES = CATEGORY_NAMES;

    private static final Set<String> STATUSES = Set.of(
        SysContractRisk.STATUS_PENDING, SysContractRisk.STATUS_HANDLING,
        SysContractRisk.STATUS_ASSESSED, SysContractRisk.STATUS_RESOLVED,
        SysContractRisk.STATUS_CLOSED);

    /** 能否被判定为「未解决、可一键解决」：已解决/已关闭不允许重复解决 */
    private static final Set<String> RESOLVABLE_STATUSES = Set.of(
        SysContractRisk.STATUS_PENDING, SysContractRisk.STATUS_HANDLING,
        SysContractRisk.STATUS_ASSESSED);

    /** 近 12 个月趋势的月份格式，与前端 {month: 'YYYY-MM'} 契约一致 */
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy-MM");

    private final SysContractRiskRepository riskRepository;

    /** 只为 scan 取合同实际数据（到期 / 逾期 / 收付差额），不做主表任何写操作 */
    private final SysContractRepository contractRepository;

    public SysContractRiskAppService(SysContractRiskRepository riskRepository,
                                     SysContractRepository contractRepository) {
        this.riskRepository = riskRepository;
        this.contractRepository = contractRepository;
    }

    /** 风险统计七数（列表页统计卡） */
    public record RiskStats(long totalRisks, long extremeRisks, long highRisks,
                            long mediumRisks, long lowRisks, long resolvedRisks,
                            long handlingRisks) {
    }

    /** 风险分布一项（按类别） */
    public record DistributionItem(String category, String categoryName, long count, double percentage) {
    }

    /** 风险趋势一项（近 12 月） */
    public record TrendItem(String month, long newRisks, long resolvedRisks, long totalRisks) {
    }

    /** scan 候选风险（不落库，前端确认后 POST /risk） */
    public record ScanCandidate(String title, String category, String categoryName,
                                String level, String levelName, String source,
                                String description) {
    }

    /** scan 附属输出：同类案例参考（按使用次数取前 3） */
    public record ScanCaseRef(String title, long useCount) {
    }

    // ==================================================================
    // 风险
    // ==================================================================

    public List<SysContractRisk> listRisks(Long contractId) {
        return riskRepository.findRisks(contractId).stream()
            .map(this::decorateRisk)
            .toList();
    }

    public SysContractRisk getRiskDetail(Long id) {
        return decorateRisk(requireRisk(id));
    }

    /**
     * 保存风险：无 id 新增，有 id 整行覆盖。
     *
     * <p>level 与 riskValue 一律服务端推导：probability/impact 校验 1-5，front 传的 level
     * 不采信，等级阈值只存在于 {@link #deriveLevel(int)} 一处。</p>
     */
    public void saveRisk(SysContractRisk risk) {
        requireContract(risk.getContractId());
        if (isBlank(risk.getTitle())) {
            throw new ServiceException("风险标题不能为空");
        }
        if (!in(CATEGORIES, risk.getCategory())) {
            throw new ServiceException("风险类别不合法：" + risk.getCategory());
        }
        checkScore(risk.getProbability(), "可能性");
        checkScore(risk.getImpact(), "影响程度");
        // 风险值 = 可能性 × 影响程度，等级按阈值推导，前端传的 level 一律以推导结果覆盖
        int riskValue = risk.getProbability() * risk.getImpact();
        risk.setRiskValue(BigDecimal.valueOf(riskValue));
        risk.setLevel(deriveLevel(riskValue));
        if (isBlank(risk.getStatus())) {
            risk.setStatus(SysContractRisk.STATUS_PENDING);
        } else if (!in(STATUSES, risk.getStatus())) {
            throw new ServiceException("风险状态不合法：" + risk.getStatus());
        }
        saveOrUpdate(risk.getId(), risk, riskRepository::insertRisk, riskRepository::updateRisk);
    }

    /** 快捷「解决」：只动 status 与 resolve_date 两列，其余信息由整行保存维护 */
    public void resolveRisk(Long id) {
        SysContractRisk risk = requireRisk(id);
        if (!in(RESOLVABLE_STATUSES, risk.getStatus())) {
            throw new ServiceException("当前状态不可标记解决：" + risk.getStatus());
        }
        riskRepository.updateRiskResolve(id, SysContractRisk.STATUS_RESOLVED, LocalDate.now());
    }

    public void removeRisk(Long id) {
        riskRepository.deleteRiskById(id);
    }

    // ==================================================================
    // 统计
    // ==================================================================

    public RiskStats riskStats(Long contractId) {
        SysContractRiskAggRow.Stats s = riskRepository.selectRiskStats(contractId);
        return new RiskStats(s.getTotalRisks(), s.getExtremeRisks(), s.getHighRisks(),
            s.getMediumRisks(), s.getLowRisks(), s.getResolvedRisks(), s.getHandlingRisks());
    }

    /**
     * 风险分布：按类别分组出 count 与 percentage。
     *
     * <p>percentage = count / 总数 × 100，保留一位小数。空表也返回空列表（前端直接渲染空态），
     * 不返回全零行——类别枚举会漂移，不如让前端按实际数据画图。</p>
     */
    public List<DistributionItem> distribution(Long contractId) {
        List<SysContractRiskAggRow.Distribution> rows = riskRepository.selectDistribution(contractId);
        long total = rows.stream().mapToLong(SysContractRiskAggRow.Distribution::getCount).sum();
        return rows.stream().map(r -> new DistributionItem(
            r.getCategory(),
            dictName(CATEGORIES, r.getCategory()),
            r.getCount(),
            total == 0 ? 0 : round1(r.getCount() * 100.0 / total)
        )).toList();
    }

    /**
     * 风险趋势：近 12 个自然月，逐月 新增/解决/累计。
     *
     * <p>数据库按「有数据的月份」返回（selectTrend），这里补出完整 12 个月骨架：
     * 前端折线图横轴如果缺月会断轴，宁可补 0 也不让前端猜月份。</p>
     */
    public List<TrendItem> trend(Long contractId) {
        YearMonth end = YearMonth.now();
        YearMonth start = end.minusMonths(11);
        Map<String, SysContractRiskAggRow.Trend> byMonth = new LinkedHashMap<>();
        for (int i = 0; i < 12; i++) {
            String key = start.plusMonths(i).format(MONTH);
            byMonth.put(key, new SysContractRiskAggRow.Trend());
        }
        for (SysContractRiskAggRow.Trend t : riskRepository.selectTrend(contractId, start.atDay(1))) {
            SysContractRiskAggRow.Trend slot = byMonth.get(t.getMonth());
            if (slot != null) {
                slot.setNewCount(t.getNewCount());
                slot.setResolvedCount(t.getResolvedCount());
            }
        }
        List<TrendItem> items = new ArrayList<>();
        long total = 0;
        for (Map.Entry<String, SysContractRiskAggRow.Trend> e : byMonth.entrySet()) {
            total += e.getValue().getNewCount();
            items.add(new TrendItem(e.getKey(), e.getValue().getNewCount(),
                e.getValue().getResolvedCount(), total));
        }
        return items;
    }

    // ==================================================================
    // 自动识别（scan）
    // ==================================================================

    /**
     * 自动识别候选风险：规则 × 合同实际数据。
     *
     * <p>命中规则产出候选行（不落库），同类别案例按使用次数附带供参考。三种条件口径：</p>
     * <ul>
     *   <li>expire_days：合同到期日距今 ≤ 阈值天数 且未过期 → 「临期」风险；
     *       过期当天起归 overdue，避免两个条件同时命中同一份合同。</li>
     *   <li>overdue：合同到期日已过 → 「逾期」风险。</li>
     *   <li>amount_ratio：未收付差额（合同金额 − 已收 − 已付）≥ 阈值金额 →
     *       「收付失衡」风险。与字段名 threshold_amount 同为金额口径，
     *       description 中写明阈值便于人工复核。</li>
     * </ul>
     *
     * <p>level 直接取规则配置值：候选行没有「可能 × 影响」评分，落库走 POST /risk 时会
     * 按真实评分重新推导，scan 阶段不必硬造分数。</p>
     */
    public Map<String, Object> scan(Long contractId) {
        SysContractInfo contract = contractRepository.findById(contractId);
        if (contract == null) {
            throw new ServiceException("合同不存在或已删除");
        }
        LocalDate today = LocalDate.now();
        List<ScanCandidate> candidates = new ArrayList<>();
        for (SysContractRiskRule rule : riskRepository.findEnabledRules()) {
            ScanCandidate hit = matchRule(rule, contract, today);
            if (hit != null) {
                candidates.add(hit);
            }
        }
        // 同类案例参考：取命中最高的类别，最多 3 条（没有候选就不查，避免空扫）
        String topCategory = candidates.isEmpty() ? null
            : candidates.stream().map(ScanCandidate::category).findFirst().orElse(null);
        List<ScanCaseRef> caseRefs = new ArrayList<>();
        if (topCategory != null) {
            for (SysContractRiskCase c : riskRepository.findTopCases(topCategory, 3)) {
                caseRefs.add(new ScanCaseRef(c.getTitle(), c.getUseCount() == null ? 0 : c.getUseCount()));
            }
        }
        return Map.of("candidates", candidates, "cases", caseRefs);
    }

    /** 单条规则对合同的实际数据做比对，不命中返回 null */
    private ScanCandidate matchRule(SysContractRiskRule rule, SysContractInfo contract, LocalDate today) {
        String type = rule.getConditionType();
        String reason = null;
        if (SysContractRiskRule.CONDITION_OVERDUE.equals(type)) {
            if (contract.getEndTime() != null && contract.getEndTime().toLocalDate().isBefore(today)) {
                reason = "合同已于 " + contract.getEndTime().toLocalDate() + " 到期，处于逾期状态";
            }
        } else if (SysContractRiskRule.CONDITION_EXPIRE_DAYS.equals(type)) {
            if (rule.getThresholdDays() != null && contract.getEndTime() != null) {
                LocalDate end = contract.getEndTime().toLocalDate();
                long days = java.time.temporal.ChronoUnit.DAYS.between(today, end);
                if (days >= 0 && days <= rule.getThresholdDays()) {
                    reason = "距合同到期 " + end + " 仅剩 " + days + " 天（阈值 "
                        + rule.getThresholdDays() + " 天）";
                }
            }
        } else if (SysContractRiskRule.CONDITION_AMOUNT_RATIO.equals(type)) {
            if (rule.getThresholdAmount() != null && contract.getContractMoney() != null) {
                BigDecimal paid = nvl(contract.getGathering()).add(nvl(contract.getPayment()));
                BigDecimal gap = contract.getContractMoney().subtract(paid);
                if (gap.compareTo(rule.getThresholdAmount()) >= 0) {
                    reason = "未收付差额 " + gap + " ≥ 阈值 "
                        + rule.getThresholdAmount() + "（合同金额 " + contract.getContractMoney() + "）";
                }
            }
        } else if (SysContractRiskRule.CONDITION_MANUAL.equals(type)) {
            // 人工规则：无条件命中，靠 description 说明执行人与提醒事项
            reason = "人工关注事项";
        }
        if (reason == null) {
            return null;
        }
        return new ScanCandidate(
            rule.getRuleName(),
            rule.getCategory(),
            dictName(CATEGORIES, rule.getCategory()),
            rule.getLevel(),
            dictName(LEVEL_NAMES, rule.getLevel()),
            reason,
            rule.getDescription());
    }

    // ==================================================================
    // 通用
    // ==================================================================

    /**
     * 等级推导（唯一来源）：
     * riskValue ≥ 20 → extreme（极高）；≥ 15 → high（高）；
     * ≥ 10 → medium（中）；否则 low（低）。
     * 与 ContractRiskTab 需求书同阈值，只允许这一处判定，禁止在别处再写一遍。
     */
    static String deriveLevel(int riskValue) {
        if (riskValue >= LEVEL_EXTREME_THRESHOLD) {
            return "extreme";
        }
        if (riskValue >= LEVEL_HIGH_THRESHOLD) {
            return "high";
        }
        if (riskValue >= LEVEL_MEDIUM_THRESHOLD) {
            return "medium";
        }
        return "low";
    }

    /** 风险行展示字段装配（三个中文名） */
    private SysContractRisk decorateRisk(SysContractRisk risk) {
        if (risk == null) {
            return null;
        }
        risk.setCategoryName(dictName(CATEGORIES, risk.getCategory()));
        risk.setLevelName(dictName(LEVEL_NAMES, risk.getLevel()));
        risk.setStatusName(dictName(STATUS_NAMES, risk.getStatus()));
        return risk;
    }

    private SysContractRisk requireRisk(Long id) {
        SysContractRisk risk = riskRepository.findRiskById(id);
        if (risk == null) {
            throw new ServiceException("风险记录不存在");
        }
        return risk;
    }

    private void requireContract(Long contractId) {
        if (contractId == null) {
            throw new ServiceException("缺少合同ID");
        }
        if (contractRepository.findById(contractId) == null) {
            throw new ServiceException("合同不存在或已删除");
        }
    }

    private static void checkScore(Integer score, String field) {
        if (score == null || score < 1 || score > 5) {
            throw new ServiceException(field + "评分需在 1-5 之间");
        }
    }

    private <T> void saveOrUpdate(Long id, T entity,
                                   java.util.function.Consumer<T> inserter,
                                   java.util.function.Predicate<T> updater) {
        if (id == null) {
            inserter.accept(entity);
            return;
        }
        if (!updater.test(entity)) {
            throw new ServiceException("数据不存在或已被他人删除");
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static boolean in(Map<String, String> dict, String code) {
        return code != null && dict.containsKey(code);
    }

    private static boolean in(Set<String> codes, String code) {
        return code != null && codes.contains(code);
    }

    private static String dictName(Map<String, String> dict, String code) {
        return code == null ? null : dict.getOrDefault(code, code);
    }

    private static double round1(double v) {
        return BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private static BigDecimal nvl(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
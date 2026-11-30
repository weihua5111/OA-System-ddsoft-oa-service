package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.api.vo.CrmBizComprehensiveVO;
import org.flowengine.crm.api.vo.CrmBizGrowthVO;
import org.flowengine.crm.api.vo.CrmCustomerStatVO;
import org.flowengine.crm.api.vo.CrmDealRateVO;
import org.flowengine.crm.api.vo.CrmDashboardBundleVO;
import org.flowengine.crm.api.vo.CrmDashboardVO;
import org.flowengine.crm.api.vo.CrmFinanceAnalysisVO;
import org.flowengine.crm.api.vo.CrmForecastVO;
import org.flowengine.crm.api.vo.CrmFunnelVO;
import org.flowengine.crm.api.vo.CrmPerformanceVO;
import org.flowengine.crm.api.vo.CrmRankVO;
import org.flowengine.crm.api.vo.CrmSummaryVO;
import org.flowengine.crm.domain.enums.CrmCustomerDimensionEnum;
import org.flowengine.crm.domain.enums.CrmRankGroupByEnum;
import org.flowengine.crm.domain.enums.CrmRankMetricEnum;
import org.flowengine.crm.domain.enums.OpportunityStageEnum;
import org.flowengine.crm.domain.query.CrmStatQuery;
import org.flowengine.crm.domain.repository.CrmStatRepository;
import org.flowengine.crm.domain.stat.CrmCustomerGroupStat;
import org.flowengine.crm.domain.stat.CrmMonthMetricStat;
import org.flowengine.crm.domain.stat.CrmOrderFact;
import org.flowengine.crm.domain.stat.CrmDashboardStat;
import org.flowengine.crm.domain.stat.CrmEmployeeProfileStat;
import org.flowengine.crm.domain.stat.CrmMonthStat;
import org.flowengine.crm.domain.stat.CrmOwnerAmountStat;
import org.flowengine.crm.domain.stat.CrmOwnerBizCountStat;
import org.flowengine.crm.domain.stat.CrmOwnerCallStat;
import org.flowengine.crm.domain.stat.CrmOwnerDeptStat;
import org.flowengine.crm.domain.stat.CrmOwnerFollowupStat;
import org.flowengine.crm.domain.stat.CrmOwnerLeadFunnelStat;
import org.flowengine.crm.domain.stat.CrmOwnerTargetStat;
import org.flowengine.crm.domain.stat.CrmStageStat;
import org.flowengine.crm.domain.stat.CrmSummaryStat;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * CRM 统计应用服务。
 *
 * <p>：编排统计口径与派生指标，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>派生指标在这一层算</b>：转化率、完成率、占比、名次都依赖多组数据之间的比较，
 * 放在取数层就得让每个取数方法把别的分组结果也传进去；
 * 这一层把取数结果按人 / 按阶段在内存里对齐后再算，
 * 顺带保证了一件事：每个派生指标的口径都写在这一处，改口径只改这一处。
 *
 * <p><b>没有事务</b>：七个端点全是只读聚合，
 * 包一层事务只会把一次读查询的连接占用时间拉长，不带来任何一致性收益。
 *
 * <p><b>取数次数是固定的</b>：每个端点 1~3 次查询，合并都在内存里做，
 * 没有任何「循环里回查数据库」的写法（性能红线里的 N+1）。
 */
@Slf4j
/**
 * 显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmStatApplicationService")
@RequiredArgsConstructor
public class CrmStatApplicationService {

    private final CrmStatRepository statRepository;

    /** 百分数基数 */
    private static final BigDecimal PERCENT_BASE = BigDecimal.valueOf(100);

    /** 金额保留两位小数 */
    private static final int MONEY_SCALE = 2;

    /** 比率保留两位小数 */
    private static final int RATE_SCALE = 2;

    /**
     * 「未分配部门」的聚合键。
     * 部门排名时，没有部门的成员不能被丢掉 ——
     * 丢掉会让部门合计对不上全体合计，看上去像这些人的业绩凭空没了。
     */
    private static final String UNASSIGNED_DEPT_KEY = "__unassigned__";

    /** 「未分配部门」的显示名 */
    private static final String UNASSIGNED_DEPT_NAME = "未分配部门";

    /**
     * 工作台概览。
     * 口径：总量类指标是部门（公司）级，不过滤归属；
     * 待办与待审批是「我的」语义，只统计当前登录人名下的。
     */
    public CrmDashboardVO dashboard() {
        CrmDashboardStat stat = statRepository.selectDashboardStat(currentUserId());
        CrmDashboardVO vo = new CrmDashboardVO();
        vo.setCustomerCount(toInt(stat.getCustomerCount()));
        vo.setLeadCount(toInt(stat.getLeadCount()));
        vo.setOpportunityCount(toInt(stat.getOpportunityCount()));
        vo.setOrderCount(toInt(stat.getOrderCount()));
        vo.setDealAmount(money(stat.getDealAmount()));
        vo.setReceivedAmount(money(stat.getReceivedAmount()));
        vo.setPendingTaskCount(toInt(stat.getPendingTaskCount()));
        vo.setPendingApprovalCount(toInt(stat.getPendingApprovalCount()));
        return vo;
    }

    /**
     * 销售漏斗。
     * 口径：六个阶段恒定输出（没有商机时数量为 0），顺序按契约 §3.4 的阶段枚举。
     * 转化率 = 本阶段数量 ÷ 上一阶段数量；输单是谈判阶段的旁支，按谈判阶段算分母。
     */
    public List<CrmFunnelVO> funnel(CrmStatQuery query) {
        CrmStatQuery effective = query == null ? new CrmStatQuery() : query;
        List<CrmStageStat> stats = statRepository.selectStageStats(effective.getDateStart(), effective.getDateEnd());

        Map<String, CrmStageStat> byStage = new HashMap<>();
        for (CrmStageStat stat : stats) {
            byStage.put(stat.getStage(), stat);
        }

        List<CrmFunnelVO> rows = new ArrayList<>();
        for (OpportunityStageEnum stage : OpportunityStageEnum.values()) {
            CrmStageStat stat = byStage.get(stage.getCode());
            CrmFunnelVO vo = new CrmFunnelVO();
            vo.setStage(stage.getCode());
            vo.setLabel(stage.getLabel());
            vo.setCount(toInt(stat == null ? null : stat.getCount()));
            vo.setAmount(money(stat == null ? null : stat.getAmount()));
            vo.setProbabilityAmount(money(stat == null ? null : stat.getProbabilityAmount()));
            vo.setConversionRate(conversionRate(stage, byStage));
            rows.add(vo);
        }
        return rows;
    }

    /**
     * 销售预测。
     * 口径：按预计成交月份分组；概率金额 = 金额 × 赢率。
     */
    public List<CrmForecastVO> forecast(CrmStatQuery query) {
        CrmStatQuery effective = query == null ? new CrmStatQuery() : query;
        List<CrmMonthStat> stats = statRepository.selectMonthStats(effective.getYear());
        List<CrmForecastVO> rows = new ArrayList<>();
        for (CrmMonthStat stat : stats) {
            CrmForecastVO vo = new CrmForecastVO();
            vo.setMonth(stat.getMonth());
            vo.setCount(toInt(stat.getCount()));
            vo.setForecastAmount(money(stat.getForecastAmount()));
            vo.setProbabilityAmount(money(stat.getProbabilityAmount()));
            rows.add(vo);
        }
        return rows;
    }

    /**
     * 业绩完成度。
     * 口径：目标额取目标表（成交金额指标），完成额取已通过审批的订单金额，
     * 两边按同一个时间窗口对齐后按人合并 —— 目标与完成不在同一个窗口里，
     * 算出来的完成率是拿上季度的目标比这个季度的业绩。
     *
     * <p><b>没有年份也没有季度时默认按本年度的月目标</b>：
     * 目标表里月目标 / 季目标 / 年目标是三套并存的口径，
     * 三个周期不加区分地加在一起会把同一个人同一段时间的目标算两遍，
     * 所以任何情况下都只取一种周期。
     */
    public List<CrmPerformanceVO> performance(CrmStatQuery query) {
        CrmStatQuery effective = query == null ? new CrmStatQuery() : query;
        Integer year = effective.getYear();
        Integer quarter = effective.getQuarter();
        if (year == null) {
            year = LocalDate.now().getYear();
        }
        DateWindow window = periodWindow(year, quarter, effective);

        List<CrmOwnerTargetStat> targets = statRepository.selectOwnerTargetStats(year, quarter);
        List<CrmOwnerAmountStat> orders = statRepository.selectOwnerOrderStats(window.start(), window.end());

        Map<Long, BigDecimal> targetByOwner = new HashMap<>();
        Map<Long, String> nameByOwner = new HashMap<>();
        for (CrmOwnerTargetStat target : targets) {
            if (target.getOwnerId() == null) {
                continue;
            }
            targetByOwner.merge(target.getOwnerId(), target.getTargetAmount(), BigDecimal::add);
            nameByOwner.putIfAbsent(target.getOwnerId(), target.getOwnerName());
        }
        Map<Long, BigDecimal> achievedByOwner = new HashMap<>();
        for (CrmOwnerAmountStat order : orders) {
            if (order.getOwnerId() == null) {
                continue;
            }
            achievedByOwner.merge(order.getOwnerId(), order.getAmount(), BigDecimal::add);
            nameByOwner.putIfAbsent(order.getOwnerId(), order.getOwnerName());
        }

        Set<Long> ownerIds = new LinkedHashSet<>(targetByOwner.keySet());
        ownerIds.addAll(achievedByOwner.keySet());

        List<CrmPerformanceVO> rows = new ArrayList<>();
        for (Long ownerId : ownerIds) {
            BigDecimal targetAmount = targetByOwner.getOrDefault(ownerId, BigDecimal.ZERO);
            BigDecimal achievedAmount = achievedByOwner.getOrDefault(ownerId, BigDecimal.ZERO);
            CrmPerformanceVO vo = new CrmPerformanceVO();
            vo.setOwnerId(ownerId);
            vo.setOwnerName(nameByOwner.get(ownerId));
            vo.setTargetAmount(money(targetAmount));
            vo.setAchievedAmount(money(achievedAmount));
            vo.setCompletionRate(rate(achievedAmount, targetAmount));
            rows.add(vo);
        }
        rows.sort(Comparator.comparing(CrmPerformanceVO::getAchievedAmount, Comparator.reverseOrder())
                .thenComparing(CrmPerformanceVO::getTargetAmount, Comparator.reverseOrder()));
        return rows;
    }

    /**
     * 销售排名。
     *
     * <p>口径：默认按成交额排；传 count 按订单数排，传 customer 按新增客户数排；
     * 8 个指标集（dealAmount / bizCount / dealOrder / payment / leadRate / profit / followup / call）
     * 各自取自己的数。
     *
     * <p><b>：原来只认三个口径，前端 8 个指标集里有 7 个取不到自己的数，
     * 全部回落成成交额排行 —— 同一个数字换 7 个名字展示。现在按指标分派取数，
     * 取不到就是取不到（对应字段留 null，页面显示「—」）。
     *
     * <p><b>部门名来自客户表</b>（商机表与订单表只冗余了部门 id），一次取回后按人合并。
     *
     * @param query 查询条件：dimension = 指标口径，groupBy = personal / dept，
     *               ownerId / deptId = 人员与部门筛选
     * @return 排行行（按名次升序）
     */
    public List<CrmRankVO> rank(CrmStatQuery query) {
        CrmStatQuery effective = query == null ? new CrmStatQuery() : query;
        CrmRankMetricEnum metric = CrmRankMetricEnum.ofCode(effective.getDimension());
        if (metric == null) {
            // 认不出来的口径按端点默认口径（成交额）处理，不是按「随便挑一个指标」处理
            metric = CrmRankMetricEnum.AMOUNT;
        }
        CrmRankGroupByEnum groupBy = CrmRankGroupByEnum.ofCode(effective.getGroupBy());
        if (groupBy == null) {
            groupBy = CrmRankGroupByEnum.PERSONAL;
        }
        DateWindow window = dateWindow(effective);

        Map<Long, CrmRankVO> byOwner = new LinkedHashMap<>();
        switch (metric) {
            case DEAL_AMOUNT -> fillDealAmount(byOwner, effective, window);
            case BIZ_COUNT -> fillBizCount(byOwner, window);
            case DEAL_ORDER -> fillDealOrder(byOwner, window);
            case PAYMENT -> fillPayment(byOwner, window);
            case LEAD_RATE -> fillLeadRate(byOwner, window);
            case PROFIT -> fillProfit(byOwner, window);
            case FOLLOWUP -> fillFollowup(byOwner, window);
            case CALL -> fillCall(byOwner, window);
            case AMOUNT, COUNT -> fillOrderAmount(byOwner, window);
            case CUSTOMER -> fillCustomerAmount(byOwner, window);
        }

        fillDept(byOwner);
        fillOwnerProfile(byOwner);

        List<CrmRankVO> rows = new ArrayList<>(byOwner.values());
        rows.removeIf(vo -> effective.getOwnerId() != null && !effective.getOwnerId().equals(vo.getOwnerId()));
        rows.removeIf(vo -> effective.getDeptId() != null && !effective.getDeptId().equals(vo.getDeptId()));

        if (groupBy == CrmRankGroupByEnum.DEPT) {
            rows = aggregateByDept(rows);
        }

        fillDerivedMetrics(rows);
        rows.sort(rankComparator(metric));

        int rank = 1;
        for (CrmRankVO vo : rows) {
            vo.setRank(rank++);
        }
        return rows;
    }

    /** 成交金额口径：已审批通过的订单金额与单量 */
    private void fillOrderAmount(Map<Long, CrmRankVO> byOwner, DateWindow window) {
        for (CrmOwnerAmountStat stat : statRepository.selectOwnerOrderStats(window.start(), window.end())) {
            CrmRankVO vo = rankRow(byOwner, stat.getOwnerId(), stat.getOwnerName());
            if (vo == null) {
                continue;
            }
            vo.setAmount(money(stat.getAmount()));
            vo.setCount(toInt(stat.getCount()));
            vo.setDealOrderCount(toInt(stat.getCount()));
        }
    }

    /** 新增客户口径（兼容旧契约，办公域业绩页在用） */
    private void fillCustomerAmount(Map<Long, CrmRankVO> byOwner, DateWindow window) {
        for (CrmOwnerAmountStat stat : statRepository.selectOwnerCustomerStats(window.start(), window.end())) {
            CrmRankVO vo = rankRow(byOwner, stat.getOwnerId(), stat.getOwnerName());
            if (vo == null) {
                continue;
            }
            vo.setAmount(money(stat.getAmount()));
            vo.setCount(toInt(stat.getCount()));
        }
    }

    /** 成交金额指标集：成交金额 + 目标金额 */
    private void fillDealAmount(Map<Long, CrmRankVO> byOwner, CrmStatQuery query, DateWindow window) {
        fillOrderAmount(byOwner, window);
        for (CrmOwnerTargetStat target : statRepository.selectMemberTargetStats(query.getYear(), query.getQuarter())) {
            CrmRankVO vo = rankRow(byOwner, target.getOwnerId(), target.getOwnerName());
            if (vo == null) {
                continue;
            }
            vo.setTargetAmount(money(target.getTargetAmount()));
        }
    }

    /** 数量指标集：线索 / 商机 / 客户 / 订单四个数量 */
    private void fillBizCount(Map<Long, CrmRankVO> byOwner, DateWindow window) {
        for (CrmOwnerBizCountStat stat : statRepository.selectOwnerBizCounts(window.start(), window.end())) {
            CrmRankVO vo = rankRow(byOwner, stat.getOwnerId(), stat.getOwnerName());
            if (vo == null) {
                continue;
            }
            vo.setLeadCount(toInt(stat.getLeadCount()));
            vo.setOpportunityCount(toInt(stat.getOpportunityCount()));
            vo.setCustomerCount(toInt(stat.getCustomerCount()));
            vo.setOrderCount(toInt(stat.getOrderCount()));
            vo.setCount(toInt(stat.getOrderCount()));
        }
    }

    /** 成交订单指标集：成交金额 + 成交产品数量 */
    private void fillDealOrder(Map<Long, CrmRankVO> byOwner, DateWindow window) {
        fillOrderAmount(byOwner, window);
        for (CrmOwnerAmountStat stat : statRepository.selectOwnerProductCounts(window.start(), window.end())) {
            CrmRankVO vo = rankRow(byOwner, stat.getOwnerId(), stat.getOwnerName());
            if (vo == null) {
                continue;
            }
            vo.setProductCount(toInt(stat.getCount()));
        }
    }

    /** 回款金额指标集：回款金额 + 回款次数 + 逾期数量 + 开票金额 */
    private void fillPayment(Map<Long, CrmRankVO> byOwner, DateWindow window) {
        for (CrmOwnerAmountStat stat : statRepository.selectOwnerPaymentStats(window.start(), window.end())) {
            CrmRankVO vo = rankRow(byOwner, stat.getOwnerId(), stat.getOwnerName());
            if (vo == null) {
                continue;
            }
            vo.setReceivedAmount(money(stat.getAmount()));
            vo.setPaymentCount(toInt(stat.getCount()));
            vo.setAmount(money(stat.getAmount()));
            vo.setCount(toInt(stat.getCount()));
        }
        for (CrmOwnerAmountStat stat : statRepository.selectOwnerOverdueCounts(window.start(), window.end())) {
            CrmRankVO vo = rankRow(byOwner, stat.getOwnerId(), stat.getOwnerName());
            if (vo != null) {
                vo.setOverdueCount(toInt(stat.getCount()));
            }
        }
        for (CrmOwnerAmountStat stat : statRepository.selectOwnerInvoiceStats(window.start(), window.end())) {
            CrmRankVO vo = rankRow(byOwner, stat.getOwnerId(), stat.getOwnerName());
            if (vo == null) {
                continue;
            }
            vo.setInvoicedAmount(money(stat.getAmount()));
            vo.setInvoicedCount(toInt(stat.getCount()));
        }
    }

    /** 线索转化率指标集：新增线索 + 已转客户 */
    private void fillLeadRate(Map<Long, CrmRankVO> byOwner, DateWindow window) {
        for (CrmOwnerLeadFunnelStat stat : statRepository.selectOwnerLeadFunnelStats(window.start(), window.end())) {
            CrmRankVO vo = rankRow(byOwner, stat.getOwnerId(), stat.getOwnerName());
            if (vo == null) {
                continue;
            }
            vo.setNewLeadCount(toInt(stat.getNewLeadCount()));
            vo.setConvertedCount(toInt(stat.getConvertedCount()));
            vo.setCount(toInt(stat.getConvertedCount()));
        }
    }

    /** 利润率指标集：成交金额 + 费用金额 */
    private void fillProfit(Map<Long, CrmRankVO> byOwner, DateWindow window) {
        fillOrderAmount(byOwner, window);
        for (CrmOwnerAmountStat stat : statRepository.selectOwnerExpenseStats(window.start(), window.end())) {
            CrmRankVO vo = rankRow(byOwner, stat.getOwnerId(), stat.getOwnerName());
            if (vo == null) {
                continue;
            }
            vo.setExpenseAmount(money(stat.getAmount()));
        }
    }

    /** 跟进次数指标集：跟进次数 + 拜访次数 + 签到次数 */
    private void fillFollowup(Map<Long, CrmRankVO> byOwner, DateWindow window) {
        for (CrmOwnerFollowupStat stat : statRepository.selectOwnerFollowupStats(window.start(), window.end())) {
            CrmRankVO vo = rankRow(byOwner, stat.getOwnerId(), stat.getOwnerName());
            if (vo == null) {
                continue;
            }
            vo.setFollowupCount(toInt(stat.getFollowupCount()));
            vo.setVisitCount(toInt(stat.getVisitCount()));
            vo.setCount(toInt(stat.getFollowupCount()));
        }
        // 签到次数（BP-05 收尾）：事实源在宿主 attendance 模块的打卡记录。
        // 数据源是有的 ⇒ 查过但没有记录就是 0（真事实），不是 null；
        // 只有「压根不在这次排行口径里」的人才不写这个数。
        for (CrmRankVO vo : byOwner.values()) {
            vo.setSignInCount(0);
        }
        // 只往已经在排行里的人身上加，不新建行 —— 打卡表没有可靠姓名，
        // 凭空造一行会出现「有打卡但查无此人」的无名行。
        for (CrmOwnerAmountStat stat : statRepository.selectOwnerCheckinCounts(window.start(), window.end())) {
            CrmRankVO vo = byOwner.get(stat.getOwnerId());
            if (vo == null) {
                continue;
            }
            vo.setSignInCount(toInt(stat.getCount()));
        }
    }

    /** 有效呼出指标集：呼出 / 有效呼出 / 呼入次数与时长 */
    private void fillCall(Map<Long, CrmRankVO> byOwner, DateWindow window) {
        for (CrmOwnerCallStat stat : statRepository.selectOwnerCallStats(window.start(), window.end())) {
            CrmRankVO vo = rankRow(byOwner, stat.getOwnerId(), stat.getOwnerName());
            if (vo == null) {
                continue;
            }
            vo.setOutCount(toInt(stat.getOutCount()));
            vo.setValidOutCount(toInt(stat.getValidOutCount()));
            vo.setInCount(toInt(stat.getInCount()));
            vo.setInDuration(toInt(stat.getInDuration()));
            vo.setValidDuration(toInt(stat.getValidDuration()));
            vo.setCount(toInt(stat.getOutCount()));
        }
    }

    /** 部门归属：成员 → 部门（取自客户表，一次查回后按人合并） */
    private void fillDept(Map<Long, CrmRankVO> byOwner) {
        for (CrmOwnerDeptStat dept : statRepository.selectOwnerDepts()) {
            if (dept.getOwnerId() == null) {
                continue;
            }
            CrmRankVO vo = byOwner.get(dept.getOwnerId());
            if (vo == null) {
                continue;
            }
            vo.setDeptId(dept.getDeptId() == null || dept.getDeptId() == 0L ? null : dept.getDeptId());
            vo.setDeptName(dept.getDeptName());
        }
    }

    /**
     * 人员姓名与部门以员工档案为准。
     *
     * <p>：排行页的人名原先有两个问题 ——
     * ① 跟进次数那个指标集的人名是 null（跟进表里根本没有姓名列），页面显示空名字；
     * ② 成交额那个指标集的人名取自业务单据上冗余的 {@code owner_name} 文本，
     * 实际数据里有「batchfix-receiver」这种根本不是人名的值。
     *
     * <p>员工档案（{@code sys_user.nick_name} / {@code sys_dept.dept_name}）是唯一权威来源，
     * 与提成页、绩效页的口径一致；档案里没有的人保留原值（不把名字清成 null）。
     */
    private void fillOwnerProfile(Map<Long, CrmRankVO> byOwner) {
        if (byOwner.isEmpty()) {
            return;
        }
        for (CrmEmployeeProfileStat profile : statRepository.selectEmployeeProfiles()) {
            CrmRankVO vo = byOwner.get(profile.getOwnerId());
            if (vo == null) {
                continue;
            }
            if (profile.getOwnerName() != null) {
                vo.setOwnerName(profile.getOwnerName());
            }
            if (profile.getDeptId() != null) {
                vo.setDeptId(profile.getDeptId());
            }
            if (profile.getDeptName() != null) {
                vo.setDeptName(profile.getDeptName());
            }
        }
    }

    /**
     * 取（或建）某成员的行。
     * 取不到归属人时返回 null —— 没有归属人的记录不进个人排名。
     */
    private CrmRankVO rankRow(Map<Long, CrmRankVO> byOwner, Long ownerId, String ownerName) {
        if (ownerId == null) {
            return null;
        }
        CrmRankVO vo = byOwner.get(ownerId);
        if (vo == null) {
            vo = new CrmRankVO();
            vo.setOwnerId(ownerId);
            byOwner.put(ownerId, vo);
        }
        if (vo.getOwnerName() == null) {
            vo.setOwnerName(ownerName);
        }
        return vo;
    }

    /**
     * 部门聚合：把「按人」的排行行合成「按部门」的排行行。
     *
     * <p>：没有部门的成员不丢弃 ——
     * 丢掉会让部门合计对不上全体合计，看起来像「这些人的业绩凭空没了」。
     * 这些人归到「未分配部门」一档。
     */
    private List<CrmRankVO> aggregateByDept(List<CrmRankVO> rows) {
        Map<String, CrmRankVO> byDept = new LinkedHashMap<>();
        for (CrmRankVO vo : rows) {
            String key = vo.getDeptId() == null ? UNASSIGNED_DEPT_KEY : String.valueOf(vo.getDeptId());
            CrmRankVO dept = byDept.get(key);
            if (dept == null) {
                dept = new CrmRankVO();
                dept.setDeptId(vo.getDeptId());
                dept.setDeptName(vo.getDeptName() == null ? UNASSIGNED_DEPT_NAME : vo.getDeptName());
                byDept.put(key, dept);
            }
            mergeInto(dept, vo);
        }
        return new ArrayList<>(byDept.values());
    }

    /** 把一行的数累加到另一行上（金额与计数都按「有值才相加」处理） */
    private void mergeInto(CrmRankVO target, CrmRankVO source) {
        target.setAmount(addMoney(target.getAmount(), source.getAmount()));
        target.setCount(addInt(target.getCount(), source.getCount()));
        target.setTargetAmount(addMoney(target.getTargetAmount(), source.getTargetAmount()));
        target.setReceivedAmount(addMoney(target.getReceivedAmount(), source.getReceivedAmount()));
        target.setInvoicedAmount(addMoney(target.getInvoicedAmount(), source.getInvoicedAmount()));
        target.setExpenseAmount(addMoney(target.getExpenseAmount(), source.getExpenseAmount()));
        target.setLeadCount(addInt(target.getLeadCount(), source.getLeadCount()));
        target.setOpportunityCount(addInt(target.getOpportunityCount(), source.getOpportunityCount()));
        target.setCustomerCount(addInt(target.getCustomerCount(), source.getCustomerCount()));
        target.setOrderCount(addInt(target.getOrderCount(), source.getOrderCount()));
        target.setDealOrderCount(addInt(target.getDealOrderCount(), source.getDealOrderCount()));
        target.setProductCount(addInt(target.getProductCount(), source.getProductCount()));
        target.setPaymentCount(addInt(target.getPaymentCount(), source.getPaymentCount()));
        target.setOverdueCount(addInt(target.getOverdueCount(), source.getOverdueCount()));
        target.setInvoicedCount(addInt(target.getInvoicedCount(), source.getInvoicedCount()));
        target.setNewLeadCount(addInt(target.getNewLeadCount(), source.getNewLeadCount()));
        target.setConvertedCount(addInt(target.getConvertedCount(), source.getConvertedCount()));
        target.setFollowupCount(addInt(target.getFollowupCount(), source.getFollowupCount()));
        target.setVisitCount(addInt(target.getVisitCount(), source.getVisitCount()));
        target.setSignInCount(addInt(target.getSignInCount(), source.getSignInCount()));
        target.setOutCount(addInt(target.getOutCount(), source.getOutCount()));
        target.setValidOutCount(addInt(target.getValidOutCount(), source.getValidOutCount()));
        target.setInCount(addInt(target.getInCount(), source.getInCount()));
        target.setInDuration(addInt(target.getInDuration(), source.getInDuration()));
        target.setValidDuration(addInt(target.getValidDuration(), source.getValidDuration()));
    }

    /**
     * 派生指标：占比 / 完成率 / 转化率 / 利润率 / 平均客单价。
     *
     * <p>：分母不存在时留 null（页面显示「—」），
     * 不填 0 —— 「没有目标」和「完成率 0%」是两回事。
     */
    private void fillDerivedMetrics(List<CrmRankVO> rows) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (CrmRankVO vo : rows) {
            if (vo.getAmount() != null) {
                totalAmount = totalAmount.add(vo.getAmount());
            }
        }
        for (CrmRankVO vo : rows) {
            vo.setDealRatio(vo.getAmount() == null ? null : rate(vo.getAmount(), totalAmount));
            vo.setFinishRate(vo.getTargetAmount() == null ? null : rate(vo.getAmount(), vo.getTargetAmount()));
            vo.setConvertRate(vo.getNewLeadCount() == null || vo.getConvertedCount() == null
                    ? null
                    : rate(vo.getConvertedCount().longValue(), vo.getNewLeadCount().longValue()));
            if (vo.getAmount() == null) {
                vo.setProfitAmount(null);
                vo.setProfitRate(null);
            } else {
                BigDecimal expense = vo.getExpenseAmount() == null ? BigDecimal.ZERO : vo.getExpenseAmount();
                BigDecimal profit = vo.getAmount().subtract(expense);
                vo.setProfitAmount(money(profit));
                vo.setProfitRate(rate(profit, vo.getAmount()));
            }
            vo.setAvgAmount(vo.getCount() == null || vo.getCount() == 0 || vo.getAmount() == null
                    ? null
                    : money(vo.getAmount().divide(BigDecimal.valueOf(vo.getCount()), MONEY_SCALE, RoundingMode.HALF_UP)));
        }
    }

    /** 名次排序：按当前指标口径的主数值倒序，取不到数的排在最后 */
    private Comparator<CrmRankVO> rankComparator(CrmRankMetricEnum metric) {
        Comparator<BigDecimal> byAmount = Comparator.nullsLast(Comparator.reverseOrder());
        Comparator<Integer> byCount = Comparator.nullsLast(Comparator.reverseOrder());
        return switch (metric) {
            case DEAL_AMOUNT, AMOUNT -> Comparator.comparing(CrmRankVO::getAmount, byAmount);
            case BIZ_COUNT, COUNT, CUSTOMER -> Comparator.comparing(CrmRankVO::getCount, byCount);
            case DEAL_ORDER -> Comparator.comparing(CrmRankVO::getDealOrderCount, byCount);
            case PAYMENT -> Comparator.comparing(CrmRankVO::getReceivedAmount, byAmount);
            case LEAD_RATE -> Comparator.comparing(CrmRankVO::getConvertRate, byAmount);
            case PROFIT -> Comparator.comparing(CrmRankVO::getProfitRate, byAmount);
            case FOLLOWUP -> Comparator.comparing(CrmRankVO::getFollowupCount, byCount);
            case CALL -> Comparator.comparing(CrmRankVO::getValidOutCount, byCount);
        };
    }

    /** 金额相加：两边都没有值时返回 null（不是 0） */
    private BigDecimal addMoney(BigDecimal left, BigDecimal right) {
        if (left == null && right == null) {
            return null;
        }
        BigDecimal sum = (left == null ? BigDecimal.ZERO : left).add(right == null ? BigDecimal.ZERO : right);
        return money(sum);
    }

    /** 计数相加：两边都没有值时返回 null（不是 0） */
    private Integer addInt(Integer left, Integer right) {
        if (left == null && right == null) {
            return null;
        }
        return toInt((left == null ? 0 : left) + (right == null ? 0 : right));
    }

    /**
     * 客户成交率分析（按月一行）。
     *
     * <p>：原型《客户成交率分析》是 1~12 月的堆叠面积图，
     * 三个系列：首次成交率% / 续约率% / 流失率%。
     *
     * <p><b>三个口径</b>：
     * <ul>
     *   <li>首次成交率 = 当月首次成交客户数 ÷ 当月新增客户数；</li>
     *   <li>续约率 = 当月续约客户数 ÷ 截至上月有过成交的客户数；</li>
     *   <li>流失率 = 当月流失客户数 ÷ 截至当月累计客户数。</li>
     * </ul>
     *
     * <p><b>首次成交怎么判</b>：把该范围内所有已审批订单按客户分组、按日期排序，
     * 客户的第一笔算首次成交，其余算续约 ——
     * 「哪个订单是某客户的第一笔」是跨行判断，放进 SQL 要写嵌套子查询，
     * 在这里只是一次排序。
     *
     * <p><b>范围口径</b>：部门 / 人员过滤落在订单上，
     * 所以「首次」是相对当前筛选范围而言的（同一客户换一个归属人再看，
     * 首次成交的月份可能不同）——这是范围口径本身的性质，不是 bug。
     *
     * <p><b>流失时间</b>：只用客户上的 lost_time（状态变成已流失那一刻写入），
     * 历史已流失的客户没有这个时间点，就不计入任何月份 ——
     * 拿 update_time 冒充会让客户在每个月都「流失一次」。
     *
     * @param year    统计年份，为空则取当前年
     * @param deptId  部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 按月一行
     */
    public List<CrmDealRateVO> dealRate(Integer year, Long deptId, Long ownerId) {
        int targetYear = year == null ? LocalDate.now().getYear() : year;
        LocalDate start = LocalDate.of(targetYear, 1, 1);
        LocalDate end = LocalDate.of(targetYear, 12, 31);

        Map<String, Long> newCustomerByMonth = countByMonth(
                statRepository.selectMonthCustomerCounts(start, end, deptId, ownerId));
        Map<String, Long> lostByMonth = countByMonth(
                statRepository.selectMonthLostCustomerCounts(start, end, deptId, ownerId));

        // 首次成交 / 续约：从全部已审批订单里判「哪笔是第一笔」
        Map<String, Long> firstDealByMonth = new TreeMap<>();
        Map<String, Long> renewByMonth = new TreeMap<>();
        Set<Long> dealtCustomers = new LinkedHashSet<>();
        boolean[] firstSeen = {};
        List<CrmOrderFact> facts = statRepository.selectApprovedOrderFacts(null, end, deptId, ownerId);
        Map<Long, Boolean> firstOrderTaken = new LinkedHashMap<>();
        for (CrmOrderFact fact : facts) {
            if (fact.getCustomerId() == null || fact.getOrderDate() == null) {
                continue;
            }
            String month = fact.getOrderDate().toString().substring(0, 7);
            if (fact.getOrderDate().isBefore(start) || fact.getOrderDate().isAfter(end)) {
                continue;
            }
            boolean first = firstOrderTaken.putIfAbsent(fact.getCustomerId(), Boolean.TRUE) == null;
            if (first) {
                firstDealByMonth.merge(month, 1L, Long::sum);
            } else {
                renewByMonth.merge(month, 1L, Long::sum);
            }
            dealtCustomers.add(fact.getCustomerId());
        }

        List<CrmDealRateVO> rows = new ArrayList<>();
        long cumulativeCustomers = 0;
        long renewBase = 0;
        for (int month = 1; month <= 12; month += 1) {
            String key = String.format("%04d-%02d", targetYear, month);
            long newCustomers = newCustomerByMonth.getOrDefault(key, 0L);
            long lost = lostByMonth.getOrDefault(key, 0L);
            long firstDeals = firstDealByMonth.getOrDefault(key, 0L);
            long renews = renewByMonth.getOrDefault(key, 0L);

            CrmDealRateVO vo = new CrmDealRateVO();
            vo.setMonth(key);
            vo.setFirstDealRate(percent(firstDeals, newCustomers));
            vo.setRenewRate(percent(renews, renewBase));
            vo.setChurnRate(percent(lost, cumulativeCustomers + newCustomers));
            rows.add(vo);

            cumulativeCustomers += newCustomers;
            renewBase += firstDeals + renews;
        }
        return rows;
    }

    /**
     * 业务综合统计（按统计周期一行）。
     *
     * <p>：原型《业务综合统计》的指标下拉有九项：
     * 跟进次数 / 跟进客户数 / 成交订单 / 成交金额 / 成交产品总数 / 销售成本 /
     * 销售利润 / 退款总额 / 回款总额。指标之间只差「取哪张表的哪一列」，
     * 所以这里按指标分派取数，派生指标（销售利润）由本层算。
     *
     * @param metric  指标 code
     * @param start   起始日期（含）
     * @param end     截止日期（含）
     * @param deptId  部门过滤
     * @param ownerId 归属人过滤
     * @return 按周期一行
     */
    public List<CrmBizComprehensiveVO> bizComprehensive(String metric, LocalDate start, LocalDate end,
                                                           Long deptId, Long ownerId) {
        String metricCode = metric == null ? "followup" : metric;
        Map<String, BigDecimal> values = new LinkedHashMap<>();
        switch (metricCode) {
            case "followup" -> values = amountByMonth(
                    statRepository.selectMonthFollowupCounts(start, end, deptId, ownerId), true);
            case "followupCustomer" -> values = amountByMonth(
                    statRepository.selectMonthFollowupCustomerCounts(start, end, deptId, ownerId), true);
            case "dealOrder" -> values = amountByMonth(
                    statRepository.selectMonthDealOrderCounts(start, end, deptId, ownerId), true);
            case "dealAmount" -> values = amountByMonth(
                    statRepository.selectMonthDealAmountStats(start, end, deptId, ownerId), false);
            case "dealProduct" -> values = amountByMonth(
                    // 成交产品总数是「各订单 products 数组里的 quantity 之和」，
                    // 取数层把它放在 amount 列（见 selectMonthProductCountStats），
                    // 所以这里要读金额列而不是计数列 —— 读计数列拿到的是「订单笔数」，
                    // 页面上的「成交产品总数」会变成订单数（两个数都叫 1，看不出来）。
                    statRepository.selectMonthProductCountStats(start, end, deptId, ownerId), false);
            case "cost" -> values = amountByMonth(
                    statRepository.selectMonthCostStats(start, end, deptId, ownerId), false);
            case "profit" -> {
                Map<String, BigDecimal> deal = amountByMonth(
                        statRepository.selectMonthDealAmountStats(start, end, deptId, ownerId), false);
                Map<String, BigDecimal> cost = amountByMonth(
                        statRepository.selectMonthCostStats(start, end, deptId, ownerId), false);
                Map<String, BigDecimal> profit = new LinkedHashMap<>();
                deal.forEach((month, amount) -> profit.put(month,
                        amount.subtract(cost.getOrDefault(month, BigDecimal.ZERO))));
                values = profit;
            }
            case "refund" -> values = amountByMonth(
                    statRepository.selectMonthRefundStats(start, end, deptId, ownerId), false);
            case "received" -> values = amountByMonth(
                    statRepository.selectMonthReceivedStats(start, end, deptId, ownerId), false);
            // 工作台指标卡迷你趋势图需要「月度原始值」序列。
            // 新增客户 / 线索 / 商机 / 订单四个月的取数方法早已存在（增长统计在用），
            // 这里把它们也暴露成综合统计指标，纯新增 case，不影响原有九项。
            case "newCustomer" -> values = amountByMonth(
                    statRepository.selectMonthCustomerCounts(start, end, deptId, ownerId), true);
            case "newLead" -> values = amountByMonth(
                    statRepository.selectMonthLeadCounts(start, end, deptId, ownerId), true);
            case "newOpportunity" -> values = amountByMonth(
                    statRepository.selectMonthOpportunityCounts(start, end, deptId, ownerId), true);
            case "newOrder" -> values = amountByMonth(
                    statRepository.selectMonthOrderCounts(start, end, deptId, ownerId), true);
            default -> values = amountByMonth(
                    statRepository.selectMonthFollowupCounts(start, end, deptId, ownerId), true);
        }
        List<CrmBizComprehensiveVO> rows = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> entry : values.entrySet()) {
            CrmBizComprehensiveVO vo = new CrmBizComprehensiveVO();
            vo.setPeriod(entry.getKey());
            vo.setValue(entry.getValue());
            rows.add(vo);
        }
        return rows;
    }

    /**
     * 工作台统计聚合：概览 + 漏斗 + 排名 + 六条月度趋势一次返回。
     * 这些端点共用 crm:stat:view 权限与统计口径，拆成八个请求
     * 会让浏览器同域并发排队；内部逐个复用原有方法，口径与单独调用完全一致。
     * 趋势与漏斗/排名的日期窗口可以不同（趋势固定近 6 个月），故分两组入参。
     */
    public CrmDashboardBundleVO dashboardBundle(LocalDate dateStart, LocalDate dateEnd,
                                                 LocalDate trendStart, LocalDate trendEnd,
                                                 String rankDimension, String rankGroupBy) {
        CrmStatQuery query = new CrmStatQuery()
                .setDateStart(dateStart)
                .setDateEnd(dateEnd)
                .setDimension(rankDimension)
                .setGroupBy(rankGroupBy);

        CrmDashboardBundleVO bundle = new CrmDashboardBundleVO();
        bundle.setDashboard(dashboard());
        bundle.setFunnel(funnel(query));
        bundle.setRank(rank(query));

        Map<String, List<CrmBizComprehensiveVO>> trends = new LinkedHashMap<>();
        for (String metric : BUNDLE_TREND_METRICS) {
            trends.put(metric, bizComprehensive(metric, trendStart, trendEnd, null, null));
        }
        bundle.setTrends(trends);
        return bundle;
    }

    /** 仪表盘六张指标卡的趋势口径，顺序即卡片顺序 */
    private static final List<String> BUNDLE_TREND_METRICS = List.of(
            "newCustomer", "newLead", "newOpportunity", "newOrder", "dealAmount", "received");

    /**
     * 业务增长统计（按年份 + 月份一行）。
     *
     * <p>：原型《业务增长统计》的指标下拉有八项，
     * 增长率口径有同比（与去年同期比）与环比（与上一周期比）两种。
     *
     * @param metric   指标 code
     * @param rateType 增长率口径：yoy 同比 / mom 环比
     * @param years    要展示的年份
     * @param deptId   部门过滤
     * @param ownerId  归属人过滤
     * @return 按年份 + 月份一行
     */
    public List<CrmBizGrowthVO> bizGrowth(String metric, String rateType, List<Integer> years,
                                           Long deptId, Long ownerId) {
        String metricCode = metric == null ? "newCustomer" : metric;
        boolean yoy = rateType == null || !"mom".equalsIgnoreCase(rateType);
        List<Integer> targetYears = years == null || years.isEmpty()
                ? List.of(LocalDate.now().getYear())
                : years.stream().sorted().toList();

        // 取数窗口要多留一段：同比要前一年，环比要上一年 12 月
        int minYear = targetYears.stream().min(Integer::compareTo).orElse(LocalDate.now().getYear());
        int maxYear = targetYears.stream().max(Integer::compareTo).orElse(LocalDate.now().getYear());
        LocalDate start = LocalDate.of(yoy ? minYear - 1 : minYear, 1, 1);
        if (!yoy && minYear == maxYear) {
            start = start.minusMonths(1);
        }
        LocalDate end = LocalDate.of(maxYear, 12, 31);

        Map<String, BigDecimal> series = growthSeries(metricCode, start, end, deptId, ownerId);
        List<CrmBizGrowthVO> rows = new ArrayList<>();
        for (Integer year : targetYears) {
            for (int month = 1; month <= 12; month += 1) {
                String key = String.format("%04d-%02d", year, month);
                // 当月没有数据按 0 算，不按 null 算。
                // 「这个月一笔成交都没有」是明确的 0，不是「算不出来」——
                // 算不出来的是基数（去年同期 / 上一周期）为 0，那才是 null。
                // 两者混为一谈的话，「从 100 掉到 0」会显示成空值，看不出是暴跌还是没数据。
                BigDecimal current = series.getOrDefault(key, BigDecimal.ZERO);
                BigDecimal base;
                if (yoy) {
                    base = series.get(String.format("%04d-%02d", year - 1, month));
                } else {
                    base = month == 1
                            ? series.get(String.format("%04d-12", year - 1))
                            : series.get(String.format("%04d-%02d", year, month - 1));
                }
                CrmBizGrowthVO vo = new CrmBizGrowthVO();
                vo.setYear(year);
                vo.setMonth(month);
                vo.setValue(growthPercent(current, base));
                rows.add(vo);
            }
        }
        return rows;
    }

    /** 增长统计的月度序列：指标 → 取哪份数据 */
    private Map<String, BigDecimal> growthSeries(String metric, LocalDate start, LocalDate end,
                                                  Long deptId, Long ownerId) {
        return switch (metric) {
            case "newOpportunity" -> amountByMonth(
                    statRepository.selectMonthOpportunityCounts(start, end, deptId, ownerId), true);
            case "newLead" -> amountByMonth(
                    statRepository.selectMonthLeadCounts(start, end, deptId, ownerId), true);
            case "newOrder" -> amountByMonth(
                    statRepository.selectMonthOrderCounts(start, end, deptId, ownerId), true);
            case "dealOrder" -> amountByMonth(
                    statRepository.selectMonthDealOrderCounts(start, end, deptId, ownerId), true);
            case "dealAmount" -> amountByMonth(
                    statRepository.selectMonthDealAmountStats(start, end, deptId, ownerId), false);
            case "receivedAmount" -> amountByMonth(
                    statRepository.selectMonthReceivedStats(start, end, deptId, ownerId), false);
            case "expenseAmount" -> amountByMonth(
                    statRepository.selectMonthExpenseStats(start, end, deptId, ownerId), false);
            default -> amountByMonth(
                    statRepository.selectMonthCustomerCounts(start, end, deptId, ownerId), true);
        };
    }

    /**
     * 财务数据分析（原型《财务数据分析》：按年 × 按月，三个系列一行返回）。
     *
     * <p>：口径与《业务综合统计》的成交金额 / 销售成本 / 销售利润完全一致
     * （同一批月度聚合取数），利润 = 成交金额 − 销售成本。
     * 当月没有数据按 0 算不按 null 算 —— 与 bizGrowth 的「当月是明确的 0，算不出来的是基数」同判据；
     * 这里没有基数问题，所以 12 个月恒有行。
     *
     * @param year    年份（null 取当年）
     * @param deptId  部门过滤
     * @param ownerId 归属人过滤
     * @return 12 行（yyyy-01 .. yyyy-12）
     */
    public List<CrmFinanceAnalysisVO> financeAnalysis(Integer year, Long deptId, Long ownerId) {
        int targetYear = year == null ? LocalDate.now().getYear() : year;
        LocalDate start = LocalDate.of(targetYear, 1, 1);
        LocalDate end = LocalDate.of(targetYear, 12, 31);

        Map<String, BigDecimal> deal = amountByMonth(
                statRepository.selectMonthDealAmountStats(start, end, deptId, ownerId), false);
        Map<String, BigDecimal> cost = amountByMonth(
                statRepository.selectMonthCostStats(start, end, deptId, ownerId), false);

        List<CrmFinanceAnalysisVO> rows = new ArrayList<>();
        for (int month = 1; month <= 12; month += 1) {
            String key = String.format("%04d-%02d", targetYear, month);
            BigDecimal dealAmount = deal.getOrDefault(key, BigDecimal.ZERO);
            BigDecimal costAmount = cost.getOrDefault(key, BigDecimal.ZERO);
            CrmFinanceAnalysisVO vo = new CrmFinanceAnalysisVO();
            vo.setPeriod(key);
            vo.setDealAmount(dealAmount);
            vo.setCostAmount(costAmount);
            vo.setProfitAmount(dealAmount.subtract(costAmount));
            rows.add(vo);
        }
        return rows;
    }

    /** 月度聚合 → 月份与计数的对应关系 */
    private Map<String, Long> countByMonth(List<CrmMonthMetricStat> stats) {
        Map<String, Long> result = new LinkedHashMap<>();
        for (CrmMonthMetricStat stat : stats) {
            result.put(stat.getMonth(), stat.getCount() == null ? 0L : stat.getCount());
        }
        return result;
    }

    /**
     * 月度聚合 → 月份与值的对应关系。
     *
     * @param useCount true 取计数（指标是「次数」），false 取金额
     */
    private Map<String, BigDecimal> amountByMonth(List<CrmMonthMetricStat> stats, boolean useCount) {
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        for (CrmMonthMetricStat stat : stats) {
            BigDecimal value = useCount
                    ? BigDecimal.valueOf(stat.getCount() == null ? 0L : stat.getCount())
                    : stat.getAmount();
            result.put(stat.getMonth(), value == null ? BigDecimal.ZERO : value);
        }
        return result;
    }

    /**
     * 比率：分母为 0 时返回 null（不是 0）。
     * 「没有分母」和「比率真的是 0」在页面上必须分开显示。
     */
    private BigDecimal percent(long part, long total) {
        if (total <= 0) {
            return null;
        }
        return BigDecimal.valueOf(part).multiply(PERCENT_BASE)
                .divide(BigDecimal.valueOf(total), RATE_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * 增长率：基数为 0 或缺数时返回 null（不是 0）。
     */
    private BigDecimal growthPercent(BigDecimal current, BigDecimal base) {
        if (current == null || base == null || base.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return current.subtract(base).multiply(PERCENT_BASE)
                .divide(base.abs(), RATE_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * 客户数据分析。
     * 口径：按维度分组统计新增客户数、跟进次数与成交金额；
     * 占比 = 该分组新增数 ÷ 全部新增数。
     * 跟进次数与成交额取客户表上的冗余快照（followup_count / total_amount），
     * 所以它们是这批客户截至当前的累计值，不随创建时间窗口截断。
     */
    public List<CrmCustomerStatVO> customerStat(CrmStatQuery query) {
        CrmStatQuery effective = query == null ? new CrmStatQuery() : query;
        CrmCustomerDimensionEnum dimension = CrmCustomerDimensionEnum.ofCode(effective.getDimension());
        if (dimension == null) {
            dimension = CrmCustomerDimensionEnum.SOURCE;
        }
        DateWindow window = dateWindow(effective);

        List<CrmCustomerGroupStat> groups = statRepository
                .selectCustomerGroupStats(dimension.getCode(), window.start(), window.end());
        long total = statRepository.countCustomers(window.start(), window.end());

        List<CrmCustomerStatVO> rows = new ArrayList<>();
        for (CrmCustomerGroupStat group : groups) {
            CrmCustomerStatVO vo = new CrmCustomerStatVO();
            vo.setDimension(dimension.getCode());
            vo.setGroupName(dimension.displayName(group.getGroupValue()));
            vo.setNewCount(toInt(group.getNewCount()));
            vo.setNewRatio(rate(group.getNewCount(), total));
            vo.setFollowupCount(toInt(group.getFollowupCount()));
            vo.setDealAmount(money(group.getDealAmount()));
            rows.add(vo);
        }
        return rows;
    }

    /**
     * 综合数据统计。
     * 考勤数读宿主 attendance 模块的打卡记录：查过没有记录就是 0（真事实），
     * 不再是「恒为 null」。
     */
    public CrmSummaryVO summary() {
        CrmSummaryStat stat = statRepository.selectSummaryStat();
        CrmSummaryVO vo = new CrmSummaryVO();
        vo.setApprovalCount(toInt(stat.getApprovalCount()));
        vo.setTaskCount(toInt(stat.getTaskCount()));
        vo.setWorkReportCount(toInt(stat.getWorkReportCount()));
        vo.setAttendanceCount(toInt(stat.getAttendanceCount()));
        vo.setWorkOrderCount(toInt(stat.getWorkOrderCount()));
        vo.setSmsSentCount(toInt(stat.getSmsSentCount()));
        vo.setEmailSentCount(toInt(stat.getEmailSentCount()));
        vo.setCallCount(toInt(stat.getCallCount()));
        return vo;
    }

    /** 阶段转化率：首阶段为 100%，其余为本阶段数量 ÷ 上一阶段数量 */
    private BigDecimal conversionRate(OpportunityStageEnum stage, Map<String, CrmStageStat> byStage) {
        OpportunityStageEnum previous = previousStage(stage);
        if (previous == null) {
            return BigDecimal.valueOf(100).setScale(RATE_SCALE, RoundingMode.HALF_UP);
        }
        long previousCount = countOf(byStage.get(previous.getCode()));
        long currentCount = countOf(byStage.get(stage.getCode()));
        if (previousCount <= 0) {
            return BigDecimal.ZERO.setScale(RATE_SCALE, RoundingMode.HALF_UP);
        }
        return rate(BigDecimal.valueOf(currentCount), BigDecimal.valueOf(previousCount));
    }

    /**
     * 上一阶段。
     *
     * <p>：流失商机是「产品报价」的旁支而不是链条的下一环 ——
     * 把它排在成交商机后面会让「产品报价 → 成交商机 → 流失商机」看上去像一条流水线，
     * 所以它的分母取产品报价阶段。
     */
    private OpportunityStageEnum previousStage(OpportunityStageEnum stage) {
        return switch (stage) {
            case INITIAL -> null;
            case COMMUNICATE -> OpportunityStageEnum.INITIAL;
            case QUOTE -> OpportunityStageEnum.COMMUNICATE;
            case WON -> OpportunityStageEnum.QUOTE;
            case LOST -> OpportunityStageEnum.QUOTE;
        };
    }

    /** 比率：分母为 0 时取 0（返回 null 或除零会让页面上出现 NaN 或空白） */
    private BigDecimal rate(BigDecimal part, BigDecimal total) {
        if (part == null || total == null || total.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(RATE_SCALE, RoundingMode.HALF_UP);
        }
        return part.multiply(PERCENT_BASE).divide(total, RATE_SCALE, RoundingMode.HALF_UP);
    }

    /** 比率：分母为 0 时取 0 */
    private BigDecimal rate(long part, long total) {
        if (total <= 0) {
            return BigDecimal.ZERO.setScale(RATE_SCALE, RoundingMode.HALF_UP);
        }
        return rate(BigDecimal.valueOf(part), BigDecimal.valueOf(total));
    }

    /** 金额统一保留两位小数 */
    private BigDecimal money(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        }
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    /** 计数转 int；超出 int 上限时截到上限，不抛异常把整个统计接口打挂 */
    private int toInt(Number value) {
        if (value == null) {
            return 0;
        }
        long raw = value.longValue();
        if (raw > Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        if (raw < Integer.MIN_VALUE) {
            return Integer.MIN_VALUE;
        }
        return (int) raw;
    }

    private long countOf(CrmStageStat stat) {
        return stat == null || stat.getCount() == null ? 0L : stat.getCount();
    }

    /** 请求里给的是日期区间 */
    private DateWindow dateWindow(CrmStatQuery query) {
        return new DateWindow(query.getDateStart(), query.getDateEnd());
    }

    /**
     * 目标周期决定的时间窗口。
     * 给了季度就是那一季，给了年份就是那一年，
     * 两者都没给才回落到请求里的日期区间 —— 目标与完成必须在同一个窗口里比。
     */
    private DateWindow periodWindow(Integer year, Integer quarter, CrmStatQuery query) {
        if (quarter != null) {
            int quarterValue = Math.min(Math.max(quarter, 1), 4);
            int yearValue = year == null ? LocalDate.now().getYear() : year;
            LocalDate start = LocalDate.of(yearValue, (quarterValue - 1) * 3 + 1, 1);
            return new DateWindow(start, start.plusMonths(3).minusDays(1));
        }
        if (year != null) {
            return new DateWindow(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
        }
        return dateWindow(query);
    }

    /** 当前登录人，取不到返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 时间窗口。
     *
     * @param start 起始日期（含），可空
     * @param end 截止日期（含），可空
     */
    private record DateWindow(LocalDate start, LocalDate end) {
    }
}

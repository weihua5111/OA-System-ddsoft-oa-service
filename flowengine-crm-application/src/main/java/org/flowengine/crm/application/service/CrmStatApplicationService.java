package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.api.vo.CrmCustomerStatVO;
import org.flowengine.crm.api.vo.CrmDashboardVO;
import org.flowengine.crm.api.vo.CrmForecastVO;
import org.flowengine.crm.api.vo.CrmFunnelVO;
import org.flowengine.crm.api.vo.CrmPerformanceVO;
import org.flowengine.crm.api.vo.CrmRankVO;
import org.flowengine.crm.api.vo.CrmSummaryVO;
import org.flowengine.crm.domain.enums.CrmCustomerDimensionEnum;
import org.flowengine.crm.domain.enums.CrmRankDimensionEnum;
import org.flowengine.crm.domain.enums.OpportunityStageEnum;
import org.flowengine.crm.domain.query.CrmStatQuery;
import org.flowengine.crm.domain.repository.CrmStatRepository;
import org.flowengine.crm.domain.stat.CrmCustomerGroupStat;
import org.flowengine.crm.domain.stat.CrmDashboardStat;
import org.flowengine.crm.domain.stat.CrmMonthStat;
import org.flowengine.crm.domain.stat.CrmOwnerAmountStat;
import org.flowengine.crm.domain.stat.CrmOwnerDeptStat;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * CRM 统计应用服务。
 *
 * <p>20261026-chenweihua：编排统计口径与派生指标，<b>只注入 Repository 端口</b>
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
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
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
     * 口径：默认按成交额排；传 count 按订单数排，传 customer 按新增客户数排。
     * 部门名来自客户表（商机表与订单表只冗余了部门 id），一次取回后按人合并。
     */
    public List<CrmRankVO> rank(CrmStatQuery query) {
        CrmStatQuery effective = query == null ? new CrmStatQuery() : query;
        CrmRankDimensionEnum dimension = CrmRankDimensionEnum.ofCode(effective.getDimension());
        if (dimension == null) {
            dimension = CrmRankDimensionEnum.AMOUNT;
        }
        DateWindow window = dateWindow(effective);

        List<CrmOwnerAmountStat> stats = dimension == CrmRankDimensionEnum.CUSTOMER
                ? statRepository.selectOwnerCustomerStats(window.start(), window.end())
                : statRepository.selectOwnerOrderStats(window.start(), window.end());
        stats.sort(switch (dimension) {
            case COUNT -> Comparator.comparing(CrmOwnerAmountStat::getCount, Comparator.reverseOrder());
            case CUSTOMER -> Comparator.comparing(CrmOwnerAmountStat::getCount, Comparator.reverseOrder());
            case AMOUNT -> Comparator.comparing(CrmOwnerAmountStat::getAmount, Comparator.reverseOrder());
        });

        Map<Long, String> deptByOwner = new HashMap<>();
        for (CrmOwnerDeptStat dept : statRepository.selectOwnerDepts()) {
            if (dept.getOwnerId() != null) {
                deptByOwner.putIfAbsent(dept.getOwnerId(), dept.getDeptName());
            }
        }

        List<CrmRankVO> rows = new ArrayList<>();
        int rank = 1;
        for (CrmOwnerAmountStat stat : stats) {
            CrmRankVO vo = new CrmRankVO();
            vo.setRank(rank++);
            vo.setOwnerId(stat.getOwnerId());
            vo.setOwnerName(stat.getOwnerName());
            vo.setDeptName(deptByOwner.get(stat.getOwnerId()));
            vo.setAmount(money(stat.getAmount()));
            vo.setCount(toInt(stat.getCount()));
            rows.add(vo);
        }
        return rows;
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
     * 考勤一项恒为 null：fe_crm_* 里没有考勤数据源，
     * 填 0 等于对外宣称「本期没有人打卡」，与「本期没有考勤数据」是两回事。
     */
    public CrmSummaryVO summary() {
        CrmSummaryStat stat = statRepository.selectSummaryStat();
        CrmSummaryVO vo = new CrmSummaryVO();
        vo.setApprovalCount(toInt(stat.getApprovalCount()));
        vo.setTaskCount(toInt(stat.getTaskCount()));
        vo.setWorkReportCount(toInt(stat.getWorkReportCount()));
        vo.setAttendanceCount(null);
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
     * <p>20261026-chenweihua：流失商机是「产品报价」的旁支而不是链条的下一环 ——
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

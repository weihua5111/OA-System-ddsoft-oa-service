package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.crm.api.vo.CrmCommissionVO;
import org.flowengine.crm.domain.query.CrmStatQuery;
import org.flowengine.crm.domain.repository.CrmStatRepository;
import org.flowengine.crm.domain.stat.CrmEmployeeProfileStat;
import org.flowengine.crm.domain.stat.CrmOwnerMonthlyStat;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 业绩提成（原型《业绩提成》）。
 *
 * <p>20261031-chenweihua（BP-05a-2）：原先这一页是拿销售排名端点的
 * amount / count 两个维度在前端拼出来的，8 列里只有「成交订单 / 成交金额」有值，
 * 「回款金额 / 提成合计」永远是「—」。这里一次给全。
 *
 * <p><b>行粒度 = 人 × 月</b>：原型的「时间」列写的是月份（2019-04），
 * 所以一行是「某个人在某一个月的提成」。不按月拆的话，
 * 几个月的回款会被并成一行，算比例时落在错误的档位上。
 *
 * <p><b>提成规则（原型《提成规则说明》面板）</b>：
 * <ul>
 *   <li>规则1（时间档）：按员工的入职年限 —— 第1年内 2%、第2年内 1.5%、第3年内及以上 1%；</li>
 *   <li>规则2（金额档）：按该行的回款金额 —— 10万以下 1%、10万-20万 2%、30万及以上 3%；</li>
 *   <li>两条规则同时满足时，<b>以合计金额最高者为准</b>。</li>
 * </ul>
 *
 * <p><b>原型金额档缺 20万~30万这一档</b>（只有 10万以下 / 10万-20万 / 30万及以上）。
 * 本实现按 1% → 2% → 3% 的线性中间值补成 <b>2.5%</b>，并在页面的规则说明里写明这是修正，
 * 不让页面上出现一个「原型里没有、代码里也不说」的档位。
 *
 * <p><b>缺数一律 null，不填 0</b>：
 * 员工的入职基准日期取不到时，时间规则不可用，
 * 此时只按金额规则算，{@code timeRatio} 为 null、{@code appliedRule} 记 {@code amount} ——
 * 不拿金额规则的结果冒充时间规则的结果。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmCommissionApplicationService {

    /** 只注入领域层的仓储端口，持久化全在 infrastructure（规范 R5） */
    private final CrmStatRepository statRepository;

    /** 金额保留两位小数 */
    private static final int MONEY_SCALE = 2;

    /** 比例保留四位小数（2.5% 要能精确表示） */
    private static final int RATIO_SCALE = 4;

    /** 百分数基数 */
    private static final BigDecimal PERCENT_BASE = BigDecimal.valueOf(100);

    /** 时间档：第1年内 2% */
    private static final BigDecimal TIME_RATIO_FIRST = BigDecimal.valueOf(2).divide(PERCENT_BASE, RATIO_SCALE, RoundingMode.HALF_UP);

    /** 时间档：第2年内 1.5% */
    private static final BigDecimal TIME_RATIO_SECOND = new BigDecimal("0.015");

    /** 时间档：第3年内及以上 1% */
    private static final BigDecimal TIME_RATIO_THIRD = BigDecimal.valueOf(1).divide(PERCENT_BASE, RATIO_SCALE, RoundingMode.HALF_UP);

    /** 金额档：10万以下 1% */
    private static final BigDecimal AMOUNT_RATIO_LOW = BigDecimal.valueOf(1).divide(PERCENT_BASE, RATIO_SCALE, RoundingMode.HALF_UP);

    /** 金额档：10万-20万 2% */
    private static final BigDecimal AMOUNT_RATIO_MID = BigDecimal.valueOf(2).divide(PERCENT_BASE, RATIO_SCALE, RoundingMode.HALF_UP);

    /** 金额档：20万-30万 2.5%（原型缺这一档，按 1%→2%→3% 线性补齐） */
    private static final BigDecimal AMOUNT_RATIO_MID_HIGH = new BigDecimal("0.025");

    /** 金额档：30万及以上 3% */
    private static final BigDecimal AMOUNT_RATIO_HIGH = BigDecimal.valueOf(3).divide(PERCENT_BASE, RATIO_SCALE, RoundingMode.HALF_UP);

    /** 金额档下界：10 万 */
    private static final BigDecimal AMOUNT_TIER_1 = new BigDecimal("100000");

    /** 金额档下界：20 万 */
    private static final BigDecimal AMOUNT_TIER_2 = new BigDecimal("200000");

    /** 金额档下界：30 万 */
    private static final BigDecimal AMOUNT_TIER_3 = new BigDecimal("300000");

    /** 生效规则：时间规则更高 */
    private static final String RULE_TIME = "time";

    /** 生效规则：金额规则更高 */
    private static final String RULE_AMOUNT = "amount";

    /** 生效规则：两条规则算出来的金额相同 */
    private static final String RULE_BOTH = "both";

    /**
     * 业绩提成列表。
     *
     * @param query 查询条件：dateStart / dateEnd = 统计区间，ownerId / deptId = 人员与部门筛选
     * @return 每人一月一行
     */
    public List<CrmCommissionVO> commission(CrmStatQuery query) {
        CrmStatQuery effective = query == null ? new CrmStatQuery() : query;
        LocalDate dateStart = effective.getDateStart();
        LocalDate dateEnd = effective.getDateEnd();

        Map<Long, CrmEmployeeProfileStat> profiles = profileIndex(statRepository.selectEmployeeProfiles());

        Map<String, CrmCommissionVO> rows = new LinkedHashMap<>();
        statRepository.selectOwnerMonthlyOrderStats(dateStart, dateEnd)
                .forEach(stat -> orderRow(rows, stat));
        statRepository.selectOwnerMonthlyPaymentStats(dateStart, dateEnd)
                .forEach(stat -> paymentRow(rows, stat));

        List<CrmCommissionVO> result = new ArrayList<>(rows.values());
        // 20261031-chenweihua（BP-05a-2）：先补员工档案（姓名 / 部门 / 入职基准日期），
        // 再按部门筛选 —— 部门归属只在员工档案里有，建行时行的 deptId 还是 null，
        // 先筛后填会把每一行都判成「不属于该部门」，筛选结果恒为空。
        result.forEach(vo -> fillProfile(vo, profiles.get(vo.getOwnerId())));
        result.removeIf(vo -> effective.getOwnerId() != null && !effective.getOwnerId().equals(vo.getOwnerId()));
        result.removeIf(vo -> effective.getDeptId() != null && !effective.getDeptId().equals(vo.getDeptId()));

        result.forEach(this::fillCommission);

        result.sort(Comparator.comparing(CrmCommissionVO::getPeriod, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(CrmCommissionVO::getPaidAmount, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(CrmCommissionVO::getOwnerName, Comparator.nullsLast(Comparator.naturalOrder())));
        return result;
    }

    /** 成交订单行：按人 × 月累加成交订单数与成交金额 */
    private void orderRow(Map<String, CrmCommissionVO> rows, CrmOwnerMonthlyStat stat) {
        CrmCommissionVO vo = row(rows, stat);
        vo.setDealOrderCount(toInt(stat.getCount()));
        vo.setDealAmount(money(stat.getAmount()));
    }

    /** 回款行：按人 × 月累加回款金额 */
    private void paymentRow(Map<String, CrmCommissionVO> rows, CrmOwnerMonthlyStat stat) {
        CrmCommissionVO vo = row(rows, stat);
        vo.setPaidAmount(money(stat.getAmount()));
    }

    /** 取（或建）某人某月的行 */
    private CrmCommissionVO row(Map<String, CrmCommissionVO> rows, CrmOwnerMonthlyStat stat) {
        if (stat.getOwnerId() == null || stat.getPeriod() == null) {
            return null;
        }
        String key = stat.getOwnerId() + "|" + stat.getPeriod();
        CrmCommissionVO vo = rows.get(key);
        if (vo == null) {
            vo = new CrmCommissionVO();
            vo.setOwnerId(stat.getOwnerId());
            vo.setOwnerName(stat.getOwnerName());
            vo.setPeriod(stat.getPeriod());
            vo.setDealOrderCount(0);
            vo.setDealAmount(zeroMoney());
            vo.setPaidAmount(zeroMoney());
            rows.put(key, vo);
        }
        return vo;
    }

    /** 补员工档案：姓名与部门以档案为准，档案里没有的退回单据上冗余的姓名 */
    private void fillProfile(CrmCommissionVO vo, CrmEmployeeProfileStat profile) {
        if (profile == null) {
            return;
        }
        if (profile.getOwnerName() != null) {
            vo.setOwnerName(profile.getOwnerName());
        }
        vo.setDeptId(profile.getDeptId());
        vo.setDeptName(profile.getDeptName());
        vo.setEntryDate(profile.getEntryDate());
        vo.setEntryDateSource(profile.getEntryDateSource());
    }

    /**
     * 算提成合计：两条规则各算一遍，取金额高的那条。
     *
     * <p>规则1（时间档）按入职年限分档，评估基准取该月的最后一天 ——
     * 提成是按月结算的，用月末评估比用月初评估更贴近「这个月的提成」，
     * 也避免同一个月里跨档时前后半月的口径不一致。
     */
    private void fillCommission(CrmCommissionVO vo) {
        BigDecimal paid = vo.getPaidAmount() == null ? zeroMoney() : vo.getPaidAmount();
        BigDecimal timeRatio = timeRatio(vo.getEntryDate(), vo.getPeriod());
        BigDecimal amountRatio = amountRatio(paid);
        vo.setTimeRatio(timeRatio);
        vo.setAmountRatio(amountRatio);

        BigDecimal byTime = timeRatio == null ? null : paid.multiply(timeRatio);
        BigDecimal byAmount = amountRatio == null ? null : paid.multiply(amountRatio);
        if (byTime == null && byAmount == null) {
            vo.setCommissionAmount(null);
            vo.setAppliedRule(null);
            return;
        }
        vo.setCommissionAmount(money(bigger(byTime, byAmount)));
        vo.setAppliedRule(appliedRule(byTime, byAmount));
    }

    /**
     * 时间规则比例：按入职年限分档。
     *
     * <p>入职年限按「完整周年」算：不满 1 年是第1年内，满 1 年不满 2 年是第2年内，
     * 满 2 年及以上是第3年内及以上。
     *
     * @param entryDate 入职基准日期，为空表示时间规则不可用
     * @param period    结算月份 yyyy-MM
     * @return 比例；入职日期为空时返回 null
     */
    private BigDecimal timeRatio(LocalDate entryDate, String period) {
        if (entryDate == null || period == null) {
            return null;
        }
        LocalDate evalDate;
        try {
            evalDate = YearMonth.parse(period).atEndOfMonth();
        } catch (RuntimeException e) {
            // 月份格式不对时算不出年限，不拿别的月份顶替
            return null;
        }
        long months = ChronoUnit.MONTHS.between(entryDate, evalDate);
        if (months < 12) {
            return TIME_RATIO_FIRST;
        }
        if (months < 24) {
            return TIME_RATIO_SECOND;
        }
        return TIME_RATIO_THIRD;
    }

    /**
     * 金额规则比例：按该行的回款金额分档。
     *
     * <p>档位边界取「大于等于下界」：10 万整算 10万-20万那一档，20 万整算 20万-30万，
     * 30 万整算 30万及以上。
     */
    private BigDecimal amountRatio(BigDecimal paidAmount) {
        if (paidAmount == null) {
            return null;
        }
        if (paidAmount.compareTo(AMOUNT_TIER_3) >= 0) {
            return AMOUNT_RATIO_HIGH;
        }
        if (paidAmount.compareTo(AMOUNT_TIER_2) >= 0) {
            return AMOUNT_RATIO_MID_HIGH;
        }
        if (paidAmount.compareTo(AMOUNT_TIER_1) >= 0) {
            return AMOUNT_RATIO_MID;
        }
        return AMOUNT_RATIO_LOW;
    }

    /** 取两条规则里金额更高的那个；有一条为 null 时取另一条 */
    private BigDecimal bigger(BigDecimal left, BigDecimal right) {
        if (left == null) {
            return right;
        }
        if (right == null) {
            return left;
        }
        return left.compareTo(right) >= 0 ? left : right;
    }

    /** 生效的是哪条规则 */
    private String appliedRule(BigDecimal byTime, BigDecimal byAmount) {
        if (byTime == null) {
            return RULE_AMOUNT;
        }
        if (byAmount == null) {
            return RULE_TIME;
        }
        int compared = byTime.compareTo(byAmount);
        if (compared > 0) {
            return RULE_TIME;
        }
        if (compared < 0) {
            return RULE_AMOUNT;
        }
        return RULE_BOTH;
    }

    /** 员工档案索引：按员工 id */
    private Map<Long, CrmEmployeeProfileStat> profileIndex(List<CrmEmployeeProfileStat> profiles) {
        Map<Long, CrmEmployeeProfileStat> index = new LinkedHashMap<>();
        if (profiles == null) {
            return index;
        }
        profiles.forEach(profile -> {
            if (profile.getOwnerId() != null) {
                index.put(profile.getOwnerId(), profile);
            }
        });
        return index;
    }

    /** 0 元（两位小数） */
    private BigDecimal zeroMoney() {
        return BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    /** 金额统一保留两位小数 */
    private BigDecimal money(BigDecimal value) {
        if (value == null) {
            return null;
        }
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    /** Long → Integer；超出 int 范围按 int 上限处理（页面只显示计数） */
    private Integer toInt(Long value) {
        if (value == null) {
            return null;
        }
        return value > Integer.MAX_VALUE ? Integer.MAX_VALUE : value.intValue();
    }
}

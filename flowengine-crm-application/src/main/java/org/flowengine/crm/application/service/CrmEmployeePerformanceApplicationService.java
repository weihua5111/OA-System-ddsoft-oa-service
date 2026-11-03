package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.crm.api.vo.CrmEmployeePerformanceVO;
import org.flowengine.crm.domain.query.CrmStatQuery;
import org.flowengine.crm.domain.repository.CrmStatRepository;
import org.flowengine.crm.domain.stat.CrmOrderFact;
import org.flowengine.crm.domain.stat.CrmOwnerAmountStat;
import org.flowengine.crm.domain.stat.CrmOwnerBizCountStat;
import org.flowengine.crm.domain.stat.CrmOwnerCallStat;
import org.flowengine.crm.domain.stat.CrmOwnerDeptStat;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 员工绩效聚合（原型《员工绩效》）。
 *
 * <p>20261031-chenweihua（BP-05）：原先这一页是拿「销售排名」端点的三个口径
 * （amount / count / customer）在前端拼出来的，20 列里只能填出 6 列，
 * 其余 14 列永远显示「—」—— 页面看着有内容，其实大部分是空的。
 * 这里一次给出 20 列中能算的 18 列。
 *
 * <p><b>口径（逐列写明，避免以后有人猜）</b>：
 * <ul>
 *   <li>新增客户 / 新增商机 / 新增线索 / 新增订单 —— 统计区间内新建的单据数；</li>
 *   <li>成交订单 / 成交金额 —— 已审批通过的订单；</li>
 *   <li>成交客户 —— 成交订单涉及的去重客户数；</li>
 *   <li>转化率 —— 成交客户 ÷ 新增客户；新增客户为 0 时返回 null（算不出，不是 0%）；</li>
 *   <li>联系记录 —— 通话记录（呼出 + 呼入）条数；</li>
 *   <li>已收款金额 —— 已审批通过的回款单；退款金额 —— 已审批通过的退款单；</li>
 *   <li>未收款金额 —— 成交金额 − 已收款金额，下限取 0（多收的部分不回冲成负数）；</li>
 *   <li>发票金额 —— 已开具的发票；费用金额 —— 不论是否已报销；</li>
 *   <li>销量排名 —— 按成交订单数；回款排名 —— 按已收款金额。名次从 1 开始，
 *       金额相同则名次相同。</li>
 * </ul>
 *
 * <p><b>仍是 null 的两列</b>：签到记录（考勤数据在宿主 attendance 模块，
 * CRM 域不重复建表）、提成金额（提成按笔回款算档位，由提成端点单独给出）。
 * 缺数一律 null（页面显示「—」），不填 0 —— 填 0 等于宣称「这一项是 0」。
 *
 * <p><b>数据范围</b>：与 {@code /crm/stat/rank} 保持同一口径 ——
 * 统计报表返回全员数据，由页面上的「全部 / 我的 / 下属」页签在客户端收敛；
 * 筛选行显式选了部门或人员时（ownerId / deptId 入参）由服务端收敛。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmEmployeePerformanceApplicationService {

    /** 只注入领域层的仓储端口，持久化全在 infrastructure（规范 R5） */
    private final CrmStatRepository statRepository;

    /** 金额保留两位小数 */
    private static final int MONEY_SCALE = 2;

    /** 比率保留两位小数 */
    private static final int RATE_SCALE = 2;

    /** 百分数基数 */
    private static final BigDecimal PERCENT_BASE = BigDecimal.valueOf(100);

    /**
     * 员工绩效列表。
     *
     * @param query 查询条件：dateStart / dateEnd = 统计区间，ownerId / deptId = 人员与部门筛选
     * @return 每人一行
     */
    public List<CrmEmployeePerformanceVO> employeePerformance(CrmStatQuery query) {
        CrmStatQuery effective = query == null ? new CrmStatQuery() : query;
        LocalDate dateStart = effective.getDateStart();
        LocalDate dateEnd = effective.getDateEnd();

        Map<Long, CrmEmployeePerformanceVO> byOwner = new LinkedHashMap<>();

        fillBizCounts(byOwner, dateStart, dateEnd);
        fillDeal(byOwner, dateStart, dateEnd);
        fillDealCustomers(byOwner, dateStart, dateEnd, effective.getDeptId(), effective.getOwnerId());
        fillCall(byOwner, dateStart, dateEnd);
        fillFinance(byOwner, dateStart, dateEnd);
        fillDept(byOwner);
        fillConversionRate(byOwner);

        List<CrmEmployeePerformanceVO> rows = new ArrayList<>(byOwner.values());
        rows.removeIf(vo -> effective.getOwnerId() != null && !effective.getOwnerId().equals(vo.getOwnerId()));
        rows.removeIf(vo -> effective.getDeptId() != null && !effective.getDeptId().equals(vo.getDeptId()));

        fillRanks(rows);
        rows.sort(Comparator.comparing(CrmEmployeePerformanceVO::getSalesRank,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(CrmEmployeePerformanceVO::getOwnerName,
                        Comparator.nullsLast(Comparator.naturalOrder())));
        return rows;
    }

    /** 新增客户 / 新增商机 / 新增线索 / 新增订单 */
    private void fillBizCounts(Map<Long, CrmEmployeePerformanceVO> byOwner, LocalDate dateStart, LocalDate dateEnd) {
        for (CrmOwnerBizCountStat stat : statRepository.selectOwnerBizCounts(dateStart, dateEnd)) {
            CrmEmployeePerformanceVO vo = row(byOwner, stat.getOwnerId(), stat.getOwnerName());
            vo.setNewCustomerCount(count(stat.getCustomerCount()));
            vo.setNewOpportunityCount(count(stat.getOpportunityCount()));
            vo.setNewLeadCount(count(stat.getLeadCount()));
            vo.setNewOrderCount(count(stat.getOrderCount()));
        }
    }

    /** 成交订单数与成交金额（已审批通过的订单） */
    private void fillDeal(Map<Long, CrmEmployeePerformanceVO> byOwner, LocalDate dateStart, LocalDate dateEnd) {
        for (CrmOwnerAmountStat stat : statRepository.selectOwnerOrderStats(dateStart, dateEnd)) {
            CrmEmployeePerformanceVO vo = row(byOwner, stat.getOwnerId(), stat.getOwnerName());
            vo.setDealOrderCount(toInt(stat.getCount()));
            vo.setDealAmount(money(stat.getAmount()));
        }
    }

    /** 成交客户数（成交订单涉及的去重客户数）与转化率 */
    private void fillDealCustomers(Map<Long, CrmEmployeePerformanceVO> byOwner,
                                   LocalDate dateStart, LocalDate dateEnd,
                                   Long deptId, Long ownerId) {
        Map<Long, Set<Long>> customersByOwner = new LinkedHashMap<>();
        for (CrmOrderFact fact : statRepository.selectApprovedOrderFacts(dateStart, dateEnd, deptId, ownerId)) {
            if (fact.getOwnerId() == null || fact.getCustomerId() == null) {
                continue;
            }
            customersByOwner.computeIfAbsent(fact.getOwnerId(), key -> new HashSet<>()).add(fact.getCustomerId());
        }
        customersByOwner.forEach((id, customerIds) -> {
            CrmEmployeePerformanceVO vo = row(byOwner, id, null);
            vo.setDealCustomerCount(customerIds.size());
        });
    }

    /** 联系记录（通话条数 = 呼出 + 呼入） */
    private void fillCall(Map<Long, CrmEmployeePerformanceVO> byOwner, LocalDate dateStart, LocalDate dateEnd) {
        for (CrmOwnerCallStat stat : statRepository.selectOwnerCallStats(dateStart, dateEnd)) {
            CrmEmployeePerformanceVO vo = row(byOwner, stat.getOwnerId(), stat.getOwnerName());
            long out = stat.getOutCount() == null ? 0L : stat.getOutCount();
            long in = stat.getInCount() == null ? 0L : stat.getInCount();
            vo.setContactRecordCount((int) (out + in));
        }
    }

    /** 已收款 / 发票 / 费用 / 退款，以及由成交额与已收款算出的未收款 */
    private void fillFinance(Map<Long, CrmEmployeePerformanceVO> byOwner, LocalDate dateStart, LocalDate dateEnd) {
        for (CrmOwnerAmountStat stat : statRepository.selectOwnerPaymentStats(dateStart, dateEnd)) {
            CrmEmployeePerformanceVO vo = row(byOwner, stat.getOwnerId(), stat.getOwnerName());
            vo.setPaidAmount(money(stat.getAmount()));
        }
        for (CrmOwnerAmountStat stat : statRepository.selectOwnerInvoiceStats(dateStart, dateEnd)) {
            CrmEmployeePerformanceVO vo = row(byOwner, stat.getOwnerId(), stat.getOwnerName());
            vo.setInvoiceAmount(money(stat.getAmount()));
        }
        for (CrmOwnerAmountStat stat : statRepository.selectOwnerExpenseStats(dateStart, dateEnd)) {
            CrmEmployeePerformanceVO vo = row(byOwner, stat.getOwnerId(), stat.getOwnerName());
            vo.setExpenseAmount(money(stat.getAmount()));
        }
        for (CrmOwnerAmountStat stat : statRepository.selectOwnerRefundStats(dateStart, dateEnd)) {
            CrmEmployeePerformanceVO vo = row(byOwner, stat.getOwnerId(), stat.getOwnerName());
            vo.setRefundAmount(money(stat.getAmount()));
        }
        byOwner.values().forEach(vo -> vo.setUnpaidAmount(unpaidAmount(vo.getDealAmount(), vo.getPaidAmount())));
    }

    /** 部门归属：成员 → 部门（取自客户表） */
    private void fillDept(Map<Long, CrmEmployeePerformanceVO> byOwner) {
        for (CrmOwnerDeptStat dept : statRepository.selectOwnerDepts()) {
            if (dept.getOwnerId() == null) {
                continue;
            }
            CrmEmployeePerformanceVO vo = row(byOwner, dept.getOwnerId(), null);
            vo.setDeptId(dept.getDeptId());
            vo.setDeptName(dept.getDeptName());
        }
    }

    /** 销量排名（成交订单数）与回款排名（已收款金额）；同值同名次 */
    private void fillRanks(List<CrmEmployeePerformanceVO> rows) {
        List<CrmEmployeePerformanceVO> byDeal = new ArrayList<>(rows);
        byDeal.removeIf(vo -> vo.getDealOrderCount() == null);
        byDeal.sort(Comparator.comparing(CrmEmployeePerformanceVO::getDealOrderCount, Comparator.reverseOrder())
                .thenComparing(CrmEmployeePerformanceVO::getOwnerName,
                        Comparator.nullsLast(Comparator.naturalOrder())));
        assignRank(byDeal, CrmEmployeePerformanceVO::getDealOrderCount, CrmEmployeePerformanceVO::setSalesRank);

        List<CrmEmployeePerformanceVO> byPayment = new ArrayList<>(rows);
        byPayment.removeIf(vo -> vo.getPaidAmount() == null);
        byPayment.sort(Comparator.comparing(CrmEmployeePerformanceVO::getPaidAmount, Comparator.reverseOrder())
                .thenComparing(CrmEmployeePerformanceVO::getOwnerName,
                        Comparator.nullsLast(Comparator.naturalOrder())));
        assignRank(byPayment, CrmEmployeePerformanceVO::getPaidAmount, CrmEmployeePerformanceVO::setPaymentRank);
    }

    /**
     * 按序打名次：数值相同则名次相同（并列第 2 名，下一个是第 4 名）。
     *
     * <p>20261031-chenweihua（BP-05a-1 修复）：并列名次必须取「这一组里第一行的位置」，
     * 不能用 {@code position - 1} —— 后者只在并列恰好两人时凑巧正确。
     * 三人以上并列时，第二个并列的人被写成 {@code position - 1}，
     * 第三个就被写成 {@code position - 1}（又大了一级）⇒ 名次变成 3/3/4/5，
     * 看起来像「有人排第 4 名」，实际那 5 个人是同一档。
     *
     * @param rows   已排好序的行
     * @param getter 取比较值
     * @param setter 写名次
     */
    private <T> void assignRank(List<CrmEmployeePerformanceVO> rows,
                                java.util.function.Function<CrmEmployeePerformanceVO, T> getter,
                                java.util.function.BiConsumer<CrmEmployeePerformanceVO, Integer> setter) {
        int position = 0;
        Integer groupRank = null;
        T previous = null;
        boolean first = true;
        for (CrmEmployeePerformanceVO vo : rows) {
            position += 1;
            T current = getter.apply(vo);
            if (first || !sameValue(previous, current)) {
                groupRank = position;
                previous = current;
                first = false;
            }
            setter.accept(vo, groupRank);
        }
    }

    /**
     * 两个值是否「同一个」。
     *
     * <p>BigDecimal 必须走 compareTo：{@code equals} 会连小数位一起比，
     * 100 与 100.00 在 equals 眼里不相等 ⇒ 并列的两行会被错判成不相等，
     * 名次就多出一级。
     */
    private boolean sameValue(Object left, Object right) {
        if (left instanceof BigDecimal a && right instanceof BigDecimal b) {
            return a.compareTo(b) == 0;
        }
        return java.util.Objects.equals(left, right);
    }

    /**
     * 取（或建）某人的行。
     *
     * <p><b>新建行时把「查过但该人没有记录」的指标置 0</b> ——
     * 0 与 null 在这一页是两回事：
     * <ul>
     *   <li>0 = 「这个人这段时间确实没有成交 / 没有回款」（查过了，结果为空集）；</li>
     *   <li>null = 「这一项没有数据源」（如签到记录、提成金额尚未实现）。</li>
     * </ul>
     * 两者混成一个「—」就会让「没有业绩的人」和「没接入的数据」长得一样。
     */
    private CrmEmployeePerformanceVO row(Map<Long, CrmEmployeePerformanceVO> byOwner, Long ownerId, String ownerName) {
        if (ownerId == null) {
            return new CrmEmployeePerformanceVO();
        }
        CrmEmployeePerformanceVO vo = byOwner.get(ownerId);
        if (vo == null) {
            vo = new CrmEmployeePerformanceVO();
            vo.setOwnerId(ownerId);
            vo.setNewCustomerCount(0);
            vo.setDealCustomerCount(0);
            vo.setContactRecordCount(0);
            vo.setNewOpportunityCount(0);
            vo.setNewLeadCount(0);
            vo.setNewOrderCount(0);
            vo.setDealOrderCount(0);
            vo.setDealAmount(zeroMoney());
            vo.setPaidAmount(zeroMoney());
            vo.setUnpaidAmount(zeroMoney());
            vo.setRefundAmount(zeroMoney());
            vo.setInvoiceAmount(zeroMoney());
            vo.setExpenseAmount(zeroMoney());
            byOwner.put(ownerId, vo);
        }
        if (vo.getOwnerName() == null && ownerName != null) {
            vo.setOwnerName(ownerName);
        }
        return vo;
    }

    /** 0 元（两位小数） */
    private BigDecimal zeroMoney() {
        return BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    /** 转化率（在所有列填完后统一算，避免填充顺序影响结果） */
    private void fillConversionRate(Map<Long, CrmEmployeePerformanceVO> byOwner) {
        byOwner.values().forEach(vo -> vo.setConversionRate(conversionRate(vo)));
    }

    /** 转化率 = 成交客户 ÷ 新增客户；新增客户为 0 时返回 null（算不出，不是 0%） */
    private BigDecimal conversionRate(CrmEmployeePerformanceVO vo) {
        Integer newCustomer = vo.getNewCustomerCount();
        Integer dealCustomer = vo.getDealCustomerCount();
        if (newCustomer == null || dealCustomer == null || newCustomer <= 0) {
            return null;
        }
        return BigDecimal.valueOf(dealCustomer)
                .multiply(PERCENT_BASE)
                .divide(BigDecimal.valueOf(newCustomer), RATE_SCALE, RoundingMode.HALF_UP);
    }

    /** 未收款金额 = 成交金额 − 已收款金额，下限取 0 */
    private BigDecimal unpaidAmount(BigDecimal dealAmount, BigDecimal paidAmount) {
        if (dealAmount == null) {
            return null;
        }
        BigDecimal unpaid = dealAmount.subtract(paidAmount == null ? BigDecimal.ZERO : paidAmount);
        if (unpaid.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        }
        return unpaid.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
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

    /**
     * 计数字段取值：null 一律当 0。
     *
     * <p>20261101-chenweihua：这里四个计数（新增客户 / 商机 / 线索 / 订单）的取数是
     * 「按 owner 分组各查一张表」，只有**该 owner 在这张表里确实有记录**时才会出现分组行。
     * 所以「分组行里没有这个计数」= 「这张表里这个 owner 一条都没有」= 查过了，结果为空集
     * ⇒ 应该是 0。此前用 {@code toInt(null)} 落成 null，页面上「这个人没加过客户」
     * 和「这一项没数据源」显示成同一个「—」，把两件事混成了一件。
     *
     * <p>口径与本类 {@code row()} 的注释一致：0 = 查过了为空集，null = 没有数据源。
     */
    private Integer count(Long value) {
        if (value == null) {
            return 0;
        }
        return value > Integer.MAX_VALUE ? Integer.MAX_VALUE : value.intValue();
    }
}

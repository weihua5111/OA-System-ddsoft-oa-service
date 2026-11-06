package org.flowengine.crm.application.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.entity.FeCrmInvoice;
import org.flowengine.crm.domain.entity.FeCrmOrder;
import org.flowengine.crm.domain.entity.FeCrmPayment;
import org.flowengine.crm.domain.entity.FeCrmPaymentPlan;
import org.flowengine.crm.domain.query.ExpenseQuery;
import org.flowengine.crm.domain.query.InvoiceQuery;
import org.flowengine.crm.domain.query.PaymentPlanQuery;
import org.flowengine.crm.domain.query.PaymentQuery;
import org.flowengine.crm.domain.query.RefundQuery;
import org.flowengine.crm.domain.query.ReimbursementQuery;
import org.flowengine.crm.domain.repository.FeCrmOrderRepository;
import org.flowengine.crm.domain.repository.FeCrmPaymentPlanRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 财务域的公共支持（BP-11）。
 *
 * <p>20261030-chenweihua：财务域有两类「不在本表里」的数据，
 * 一类要收敛口径、一类要聚合回填，都被分散在各个应用服务里各写一遍：
 *
 * <ol>
 *   <li><b>数据权限口径</b>：财务域此前自己写了一份只认 owner_id 的 withOwnerScope，
 *       「下属」页签（按 dept_id 收敛）在这份口径里根本落不下去，
 *       表现就是「下属」页签查出来的与「我的」一模一样。</li>
 *   <li><b>聚合列</b>：「订单总金额」在 {@code fe_crm_order}，
 *       「逾期状态 / 逾期天数」要看该订单的回款计划，「订单归属人」也是订单的属性。</li>
 * </ol>
 *
 * <p>故两类口径都收敛到本类，<b>应用服务与导出取数共用同一份实现</b> ——
 * 口径分叉的表现是「页面上筛出来的和导出来的不一样」，极难定位。
 *
 * <p>口径（回款计划页与回款单页必须一致，否则两页对同一笔业务给出相反结论）：
 * <ul>
 *   <li><b>期次逾期</b> = 计划回款日期已过 且 该期次尚未收齐（状态 ≠ 已回款）；</li>
 *   <li><b>回款单逾期</b> = 该单据所属订单下存在逾期期次；
 *       逾期天数取该订单下逾期期次里最久的一档；</li>
 *   <li><b>未回款金额</b> = 计划回款金额 − 已回款金额，下限 0（多收的部分不抵消别的期次）；</li>
 *   <li><b>订单总金额</b> = {@code fe_crm_order.amount}。</li>
 * </ul>
 *
 * <p><b>回款计划不是例外</b>：20261106-chenweihua（审计 B5）修正。原先这里写着
 * 「公司级资源、列表不收敛」，于是同一个口径出现了两种做法 ——
 * 回款单页收敛到「我的」，回款计划页给全量，两页对同一笔应收给出相反的数字；
 * 而前端回款计划页一直在发 {@code scope=mine}（超管发 all），后端把这个参数直接丢掉，
 * 属于「界面按配置取值、后端按另一套取值」的分叉。
 * 契约 §2.2 的免收敛名单只有「目标、报表、审批单、部门级统计」，
 * 回款计划带 owner_id（责任人）、挂在客户/订单下，不在名单里 ⇒ 与其余四张财务单据同一口径，
 * 只在「按客户 / 按订单看这一份子资源」时豁免收敛（与联系人同一处理）。
 */
@Slf4j
@Component("crmFinanceSupport")
@RequiredArgsConstructor
public class CrmFinanceSupport {

    /** 逾期状态：正常 */
    public static final String OVERDUE_NORMAL = "normal";

    /** 逾期状态：逾期 */
    public static final String OVERDUE_OVERDUE = "overdue";

    /** 回款计划状态：已回款（该期次已收齐） */
    private static final String PLAN_STATUS_RECEIVED = "received";

    /**
     * 恒不匹配的订单 id。
     * 20261030-chenweihua（BP-11）：查「逾期」而一个逾期订单都没有时，
     * 结果必须是空集；用 -1 表达空集，放行全部就是「筛了没反应」。
     */
    private static final long UNKNOWN_ORDER_ID = -1L;

    private final FeCrmOrderRepository orderRepository;

    private final FeCrmPaymentPlanRepository paymentPlanRepository;

    /* ------------------------------------------------------------------ */
    /* 查询口径                                                            */
    /* ------------------------------------------------------------------ */

    /**
     * 回款单查询口径：数据权限收敛 + 逾期状态的两步查询。
     *
     * @param query 调用方传入的查询条件（原地改写）
     * @return 同一个查询条件（方便链式使用）
     */
    public PaymentQuery preparePaymentQuery(PaymentQuery query) {
        PaymentQuery effective = query == null ? new PaymentQuery() : query;
        CrmDataScopeResolver.resolve(
                effective.getScope(),
                effective::getOwnerId,
                effective::setOwnerId,
                effective::getDeptId,
                effective::setDeptId,
                null,
                null,
                true,
                true);
        applyOverdueFilter(effective);
        return effective;
    }

    /**
     * 回款计划查询口径：数据权限收敛（与回款单 / 发票 / 费用 / 退款 / 报销同一份实现）。
     *
     * <p>20261106-chenweihua（审计 B5）：这个方法此前「什么也不做」，而导出取数走的就是它、
     * 列表却绕过它 —— 前端一直在发 {@code scope}，于是页面给全量、导出按口径，
     * 同一份筛选条件的行数对不上。现在列表也走这里，两侧共用一份口径。
     * 豁免只留给子资源视图（按客户 / 按订单看这一份计划，与联系人同一处理）。
     *
     * @param query 调用方传入的查询条件（原地改写）
     * @return 同一个查询条件
     */
    public PaymentPlanQuery preparePaymentPlanQuery(PaymentPlanQuery query) {
        PaymentPlanQuery effective = query == null ? new PaymentPlanQuery() : query;
        boolean subResourceView = effective.getCustomerId() != null
                || effective.getOrderId() != null
                || (effective.getOrderIds() != null && !effective.getOrderIds().isEmpty());
        CrmDataScopeResolver.resolve(
                effective.getScope(),
                effective::getOwnerId,
                effective::setOwnerId,
                effective::getDeptId,
                effective::setDeptId,
                null,
                null,
                true,
                true,
                subResourceView);
        return effective;
    }

    /** 发票查询口径：数据权限收敛 */
    public InvoiceQuery prepareInvoiceQuery(InvoiceQuery query) {
        InvoiceQuery effective = query == null ? new InvoiceQuery() : query;
        CrmDataScopeResolver.resolve(
                effective.getScope(),
                effective::getOwnerId,
                effective::setOwnerId,
                effective::getDeptId,
                effective::setDeptId,
                null,
                null,
                true,
                true);
        return effective;
    }

    /** 费用查询口径：数据权限收敛 */
    public ExpenseQuery prepareExpenseQuery(ExpenseQuery query) {
        ExpenseQuery effective = query == null ? new ExpenseQuery() : query;
        CrmDataScopeResolver.resolve(
                effective.getScope(),
                effective::getOwnerId,
                effective::setOwnerId,
                effective::getDeptId,
                effective::setDeptId,
                null,
                null,
                true,
                true);
        return effective;
    }

    /** 退款单查询口径：数据权限收敛 */
    public RefundQuery prepareRefundQuery(RefundQuery query) {
        RefundQuery effective = query == null ? new RefundQuery() : query;
        CrmDataScopeResolver.resolve(
                effective.getScope(),
                effective::getOwnerId,
                effective::setOwnerId,
                effective::getDeptId,
                effective::setDeptId,
                null,
                null,
                true,
                true);
        return effective;
    }

    /**
     * 报销单查询口径：数据权限收敛。
     *
     * <p>20261030-chenweihua（BP-11）：报销单的归属维度是**申请人**（applicant_id），
     * 不是 owner_id，所以把解析器的「归属人」位映射到 applicantId ——
     * 「我的」= 我申请的，「下属」= 本部门申报的，「全部」= 超管可见全量。
     */
    public ReimbursementQuery prepareReimbursementQuery(ReimbursementQuery query) {
        ReimbursementQuery effective = query == null ? new ReimbursementQuery() : query;
        CrmDataScopeResolver.resolve(
                effective.getScope(),
                effective::getApplicantId,
                effective::setApplicantId,
                effective::getDeptId,
                effective::setDeptId,
                null,
                null,
                true,
                true);
        return effective;
    }

    /**
     * 逾期状态筛选（BP-11）。
     *
     * <p>20261030-chenweihua：逾期是**订单级**属性 —— 该订单的回款计划里
     * 有「已过计划日且未收齐」的期次才算逾期。回款单表里没有这一列，
     * 且一条 SQL 表达不出来（要跨表比较），故分两步：
     * 先查逾期期次所属的订单集合，再按订单 id 过滤回款单。
     */
    private void applyOverdueFilter(PaymentQuery query) {
        String status = query.getOverdueStatus();
        if (StringUtils.isBlank(status)) {
            return;
        }
        Set<Long> overdueOrderIds = loadOverdueOrderIds();
        if (OVERDUE_OVERDUE.equals(status)) {
            // 没有任何逾期订单时结果是空集：用恒不匹配的 id 表达空集，不能放行全部
            query.setOverdueOrderIds(overdueOrderIds.isEmpty()
                    ? List.of(UNKNOWN_ORDER_ID)
                    : new ArrayList<>(overdueOrderIds));
            return;
        }
        query.setExcludeOverdueOrderIds(new ArrayList<>(overdueOrderIds));
    }

    /* ------------------------------------------------------------------ */
    /* 聚合列回填                                                          */
    /* ------------------------------------------------------------------ */

    /**
     * 回填回款单的聚合列：订单总金额 / 逾期状态 / 逾期天数。
     *
     * @param rows 本页回款单（原地回填）
     */
    public void fillPaymentAggregates(List<FeCrmPayment> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Set<Long> orderIds = collectOrderIds(rows, row -> ((FeCrmPayment) row).getOrderId());
        Map<Long, FeCrmOrder> orders = loadOrders(orderIds);
        Map<Long, List<FeCrmPaymentPlan>> plansByOrder = loadPlansByOrderIds(orderIds);
        LocalDate today = LocalDate.now();
        for (FeCrmPayment row : rows) {
            FeCrmOrder order = row.getOrderId() == null ? null : orders.get(row.getOrderId());
            row.setOrderAmount(order == null ? null : order.getAmount());
            OverdueInfo overdue = row.getOrderId() == null ? null : overdueOf(plansByOrder.get(row.getOrderId()), today);
            if (overdue == null) {
                row.setOverdue(OVERDUE_NORMAL);
                row.setOverdueDays(0);
            } else {
                row.setOverdue(OVERDUE_OVERDUE);
                row.setOverdueDays(overdue.days());
            }
        }
    }

    /**
     * 回填回款计划的聚合列：未回款金额 / 逾期天数 / 订单总金额。
     *
     * @param rows 本页回款计划（原地回填）
     */
    public void fillPaymentPlanAggregates(List<FeCrmPaymentPlan> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Set<Long> orderIds = collectOrderIds(rows, row -> ((FeCrmPaymentPlan) row).getOrderId());
        Map<Long, FeCrmOrder> orders = loadOrders(orderIds);
        LocalDate today = LocalDate.now();
        for (FeCrmPaymentPlan row : rows) {
            row.setUnreceivedAmount(unreceivedOf(row));
            row.setOverdueDays(overdueDaysOf(row, today));
            FeCrmOrder order = row.getOrderId() == null ? null : orders.get(row.getOrderId());
            row.setOrderAmount(order == null ? null : order.getAmount());
            row.setOrderOwnerName(order == null ? null : order.getOwnerName());
        }
    }

    /**
     * 回填发票的聚合列：订单归属人。
     *
     * @param rows 本页发票（原地回填）
     */
    public void fillInvoiceAggregates(List<FeCrmInvoice> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Set<Long> orderIds = collectOrderIds(rows, row -> ((FeCrmInvoice) row).getOrderId());
        Map<Long, FeCrmOrder> orders = loadOrders(orderIds);
        for (FeCrmInvoice row : rows) {
            FeCrmOrder order = row.getOrderId() == null ? null : orders.get(row.getOrderId());
            row.setOrderOwnerName(order == null ? null : order.getOwnerName());
        }
    }

    /**
     * 取当前所有「存在逾期期次」的订单 id 集合。
     *
     * <p>20261030-chenweihua：回款单的「逾期状态」是订单级属性，
     * 而订单 id 藏在回款计划里 —— 没法用一条 SQL 直接筛回款单，
     * 故先查一次逾期期次拿到订单集合，再按订单 id 过滤回款单（两步查询）。
     *
     * @return 逾期订单 id 集合（无逾期时是空集）
     */
    public Set<Long> loadOverdueOrderIds() {
        PaymentPlanQuery query = new PaymentPlanQuery();
        query.setOverdueOnly(Boolean.TRUE);
        List<FeCrmPaymentPlan> plans = paymentPlanRepository.selectList(query);
        Set<Long> orderIds = new LinkedHashSet<>();
        for (FeCrmPaymentPlan plan : plans) {
            if (plan.getOrderId() != null) {
                orderIds.add(plan.getOrderId());
            }
        }
        return orderIds;
    }

    /* ------------------------------------------------------------------ */
    /* 内部工具                                                            */
    /* ------------------------------------------------------------------ */

    /** 收集本批数据里出现过的订单 id（去重、忽略空值） */
    private Set<Long> collectOrderIds(List<?> rows, java.util.function.Function<Object, Long> orderIdGetter) {
        Set<Long> orderIds = new LinkedHashSet<>();
        for (Object row : rows) {
            Long orderId = orderIdGetter.apply(row);
            if (orderId != null) {
                orderIds.add(orderId);
            }
        }
        return orderIds;
    }

    /** 按订单 id 批量取订单 */
    private Map<Long, FeCrmOrder> loadOrders(Set<Long> orderIds) {
        if (orderIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, FeCrmOrder> orders = new HashMap<>();
        for (FeCrmOrder order : orderRepository.selectByIds(new ArrayList<>(orderIds))) {
            orders.put(order.getId(), order);
        }
        return orders;
    }

    /** 按订单 id 批量取回款计划，并按订单 id 分组 */
    private Map<Long, List<FeCrmPaymentPlan>> loadPlansByOrderIds(Set<Long> orderIds) {
        if (orderIds.isEmpty()) {
            return Map.of();
        }
        PaymentPlanQuery query = new PaymentPlanQuery();
        query.setOrderIds(new ArrayList<>(orderIds));
        Map<Long, List<FeCrmPaymentPlan>> grouped = new HashMap<>();
        for (FeCrmPaymentPlan plan : paymentPlanRepository.selectList(query)) {
            grouped.computeIfAbsent(plan.getOrderId(), key -> new ArrayList<>()).add(plan);
        }
        return grouped;
    }

    /** 订单下是否存在逾期期次；存在则返回最久的一档逾期天数 */
    private OverdueInfo overdueOf(List<FeCrmPaymentPlan> plans, LocalDate today) {
        if (plans == null || plans.isEmpty()) {
            return null;
        }
        int maxDays = 0;
        boolean overdue = false;
        for (FeCrmPaymentPlan plan : plans) {
            if (plan.getPlanDate() == null || !plan.getPlanDate().isBefore(today)) {
                continue;
            }
            if (isReceived(plan)) {
                continue;
            }
            overdue = true;
            maxDays = Math.max(maxDays, (int) ChronoUnit.DAYS.between(plan.getPlanDate(), today));
        }
        return overdue ? new OverdueInfo(maxDays) : null;
    }

    /** 单个期次的逾期天数（未收齐且计划日已过才有值） */
    private int overdueDaysOf(FeCrmPaymentPlan plan, LocalDate today) {
        if (plan.getPlanDate() == null || !plan.getPlanDate().isBefore(today) || isReceived(plan)) {
            return 0;
        }
        return (int) ChronoUnit.DAYS.between(plan.getPlanDate(), today);
    }

    /** 该期次是否已收齐 */
    private boolean isReceived(FeCrmPaymentPlan plan) {
        return PLAN_STATUS_RECEIVED.equals(plan.getStatus());
    }

    /** 未回款金额 = 计划金额 − 已回款金额，下限 0 */
    private BigDecimal unreceivedOf(FeCrmPaymentPlan plan) {
        BigDecimal planAmount = plan.getPlanAmount() == null ? BigDecimal.ZERO : plan.getPlanAmount();
        BigDecimal received = plan.getReceivedAmount() == null ? BigDecimal.ZERO : plan.getReceivedAmount();
        BigDecimal unreceived = planAmount.subtract(received);
        return unreceived.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : unreceived;
    }

    /** 逾期信息：天数 */
    private record OverdueInfo(int days) {
    }
}

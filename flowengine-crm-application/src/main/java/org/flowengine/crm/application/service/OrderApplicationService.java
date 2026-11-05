package org.flowengine.crm.application.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.ApprovalActionCmd;
import org.flowengine.crm.application.cmd.ApprovalTransferCmd;
import org.flowengine.crm.application.cmd.BizChangeLogCmd;
import org.flowengine.crm.application.cmd.CrmApprovalFlowCmd;
import org.flowengine.crm.application.cmd.CrmDocDetailCmd;
import org.flowengine.crm.application.cmd.OpportunityConvertCmd;
import org.flowengine.crm.application.cmd.OrderCmd;
import org.flowengine.crm.application.cmd.OrderTransferCmd;
import org.flowengine.crm.application.support.CrmApprovalActorGuard;
import org.flowengine.crm.application.support.CrmApproverResolver;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.api.vo.CrmDocDetailVO;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.entity.FeCrmExpense;
import org.flowengine.crm.domain.entity.FeCrmInvoice;
import org.flowengine.crm.domain.entity.FeCrmOpportunity;
import org.flowengine.crm.domain.entity.FeCrmOrder;
import org.flowengine.crm.domain.entity.FeCrmPayment;
import org.flowengine.crm.domain.enums.ApprovalActionEnum;
import org.flowengine.crm.domain.enums.ApprovalBizTypeEnum;
import org.flowengine.crm.domain.enums.ApprovalStatusEnum;
import org.flowengine.crm.domain.enums.CrmDocDomainEnum;
import org.flowengine.crm.domain.enums.CrmFlowActionEnum;
import org.flowengine.crm.domain.enums.FinanceApprovalStatusEnum;
import org.flowengine.crm.domain.enums.InvoiceStatusEnum;
import org.flowengine.crm.domain.enums.OrderDeliveryStatusEnum;
import org.flowengine.crm.domain.enums.OrderPayStatusEnum;
import org.flowengine.crm.domain.enums.OrderStatusEnum;
import org.flowengine.crm.domain.query.ApprovalQuery;
import org.flowengine.crm.domain.query.ExpenseQuery;
import org.flowengine.crm.domain.query.InvoiceQuery;
import org.flowengine.crm.domain.query.OrderQuery;
import org.flowengine.crm.domain.query.PaymentQuery;
import org.flowengine.crm.domain.repository.FeCrmApprovalRepository;
import org.flowengine.crm.domain.repository.FeCrmExpenseRepository;
import org.flowengine.crm.domain.repository.FeCrmInvoiceRepository;
import org.flowengine.crm.domain.repository.FeCrmOpportunityRepository;
import org.flowengine.crm.domain.repository.FeCrmOrderRepository;
import org.flowengine.crm.domain.repository.FeCrmPaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.flowengine.crm.domain.support.CrmFlagSupport;

/**
 * 订单应用服务。
 *
 * <p>20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>订单状态与审批单状态同源</b>：提交审批建审批单并把订单置审批中，
 * 审批与撤销把两边一起改。两边各改各的必然出现「审批已通过、订单还在审批中」，
 * 而这种分裂在业务上无法自愈 —— 没人会记得去手工改一次订单状态。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmOrderApplicationService")
@RequiredArgsConstructor
public class OrderApplicationService {

    private final FeCrmOrderRepository orderRepository;

    private final FeCrmApprovalRepository approvalRepository;

    /**
     * 20261030-chenweihua（BP-09）：转移订单时按原型勾选的「选择类型」一并转移关联记录。
     * 只注入 Repository 端口（规范 R4），不引其它模块的实现。
     */
    private final FeCrmOpportunityRepository opportunityRepository;

    private final FeCrmPaymentRepository paymentRepository;

    private final FeCrmExpenseRepository expenseRepository;

    private final FeCrmInvoiceRepository invoiceRepository;

    private final CrmBizChangeLogApplicationService bizChangeLogApplicationService;

    /**
     * 20261104-chenweihua（BP-04）：审批动作流水。
     * 订单详情页的「订单动态」区此前只有前端硬拼的两条（已提交 / 审批结果），
     * 现在由这里写的轨迹渲染。
     */
    private final CrmApprovalFlowApplicationService approvalFlowApplicationService;

    /** 20261104-chenweihua（BP-04）：统一单据详情（状态 + 可执行动作 + 审批轨迹） */
    private final CrmDocDetailApplicationService docDetailApplicationService;

    /** 20261104-chenweihua（BP-04）：审批人指派（部门负责人 = 一级审批人） */
    private final CrmApproverResolver approverResolver;

    /** 20261104-chenweihua（BP-04）：审批越权守卫（已指派 ⇒ 必须是指派人） */
    private final CrmApprovalActorGuard approvalActorGuard;

    /** 分页上限：超过这个条数的翻页请求一律截断，避免一次拉爆内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定每页条数时的默认值 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 取不到登录人时的兜底负责人：恒不匹配任何真实用户 */
    private static final long UNKNOWN_OWNER_ID = -1L;

    /** 订单编号前缀，最终编号 = 前缀 + 雪花 id */
    private static final String ORDER_NO_PREFIX = "ORD";

    /** 审批单号前缀，最终编号 = 前缀 + 雪花 id */
    private static final String APPROVAL_NO_PREFIX = "APV";

    /** 转移原因在备注里的留痕标记（20261030-chenweihua · BP-09） */
    private static final String TRANSFER_TRACE_PREFIX = "[转交] ";

    /** 分页查订单 */
    public PageResult<FeCrmOrder> page(int pageNum, int pageSize, OrderQuery query) {
        applyOwnerScope(query);
        int page = pageNum < 1 ? 1 : pageNum;
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        PageResult<FeCrmOrder> result = orderRepository.selectPage(page, size, query);
        fillAmountAggregates(result.getRows());
        return result;
    }

    /**
     * 回填「已回款金额 / 已开票金额」。
     *
     * <p>20261030-chenweihua（BP-09）：这两列不是订单表上的列 ——
     * 回款单在 fe_crm_payment、发票在 fe_crm_invoice，与订单不在一张表里。
     * 原型《全部订单》的默认 8 列里有这两列，缺了它们表格就少了两列。
     *
     * <p>两张表各查一次再按订单 id 分组 —— 逐行回查就是 N+1（10 条订单 = 20 次查询）。
     *
     * <p>只统计**已生效**的单据：回款取审批通过的，发票取已开具的。
     * 草稿态和被否决的回款不是「已回款」，算进去会让订单看起来早就结清了。
     */
    private void fillAmountAggregates(List<FeCrmOrder> orders) {
        if (orders == null || orders.isEmpty()) {
            return;
        }
        List<Long> orderIds = orders.stream()
                .map(FeCrmOrder::getId)
                .filter(id -> id != null)
                .toList();
        if (orderIds.isEmpty()) {
            return;
        }
        Map<Long, BigDecimal> paid = new HashMap<>();
        for (FeCrmPayment payment : paymentRepository.selectList(
                new PaymentQuery().setOrderIds(orderIds).setStatus(FinanceApprovalStatusEnum.APPROVED.getCode()))) {
            if (payment.getOrderId() == null || payment.getAmount() == null) {
                continue;
            }
            paid.merge(payment.getOrderId(), payment.getAmount(), BigDecimal::add);
        }
        Map<Long, BigDecimal> invoiced = new HashMap<>();
        for (FeCrmInvoice invoice : invoiceRepository.selectList(
                new InvoiceQuery().setOrderIds(orderIds).setStatus(InvoiceStatusEnum.ISSUED.getCode()))) {
            if (invoice.getOrderId() == null || invoice.getAmount() == null) {
                continue;
            }
            invoiced.merge(invoice.getOrderId(), invoice.getAmount(), BigDecimal::add);
        }
        for (FeCrmOrder order : orders) {
            order.setPaidAmount(paid.get(order.getId()));
            order.setInvoicedAmount(invoiced.get(order.getId()));
        }
    }

    /** 查订单列表（下拉选择用） */
    public List<FeCrmOrder> list(OrderQuery query) {
        applyOwnerScope(query);
        return orderRepository.selectList(query);
    }

    /** 订单详情 */
    public FeCrmOrder detail(Long id) {
        FeCrmOrder exist = requireExists(id);
        // 安全整改（SEC-29-05）：订单含金额/客户/产品明细，此前只校验存在性即可按 id 枚举读取
        assertScope(exist);
        return exist;
    }

    /**
     * 判断商机是否已经转过订单。
     * 20261026-chenweihua：这里刻意不走数据范围收敛 ——
     * 「这个商机有没有订单」是单据本身的事实，跟当前登录人能不能看见那条订单无关；
     * 一旦收敛，非超管在别的同事名下有订单的商机就会被误判成「没转过」而允许删除。
     *
     * @param opportunityId 商机 id
     * @return 是否存在关联订单
     */
    public boolean existsByOpportunity(Long opportunityId) {
        if (opportunityId == null) {
            return false;
        }
        OrderQuery query = new OrderQuery();
        query.setOpportunityId(opportunityId);
        return !orderRepository.selectList(query).isEmpty();
    }

    /**
     * 新建订单。
     * 20261026-chenweihua：订单号由服务端按雪花 id 生成而不是让前端传 ——
     * 前端传的编号会被并发提交撞号，且撞号后没法判断是哪条单。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(OrderCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("订单信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getOrderName())) {
            throw new ServiceException("订单名称不能为空");
        }
        if (cmd.getCustomerId() == null) {
            throw new ServiceException("所属客户不能为空");
        }
        if (cmd.getOwnerId() == null) {
            throw new ServiceException("负责人不能为空");
        }
        Long id = IdWorker.getId();
        FeCrmOrder order = new FeCrmOrder();
        order.setId(id);
        order.setOrderNo(StringUtils.isBlank(cmd.getOrderNo()) ? ORDER_NO_PREFIX + id : cmd.getOrderNo());
        order.setOrderName(cmd.getOrderName());
        order.setCustomerId(cmd.getCustomerId());
        order.setCustomerName(cmd.getCustomerName());
        order.setOpportunityId(cmd.getOpportunityId());
        order.setOpportunityName(cmd.getOpportunityName());
        order.setAmount(cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount());
        order.setProducts(toJsonText(cmd.getProducts(), "[]"));
        order.setOrderStatus(normalizeOrderStatus(cmd.getOrderStatus(), OrderStatusEnum.UNSUBMITTED.getCode()));
        order.setPayStatus(normalizePayStatus(cmd.getPayStatus()));
        order.setDeliveryStatus(normalizeDeliveryStatus(cmd.getDeliveryStatus()));
        order.setOrderDate(cmd.getOrderDate() == null ? LocalDate.now() : cmd.getOrderDate());
        order.setDeliveryDate(cmd.getDeliveryDate());
        order.setOwnerId(cmd.getOwnerId());
        order.setOwnerName(cmd.getOwnerName());
        order.setDeptId(cmd.getDeptId());
        order.setTeam(toJsonText(cmd.getTeam(), "[]"));
        order.setRemark(cmd.getRemark());
        fillAuditFields(order);
        orderRepository.insert(order);
        return order.getId();
    }

    /**
     * 商机转订单。
     * 20261026-chenweihua：客户、金额、产品、负责人全部从商机带过来，
     * 只补订单独有的下单日期 / 交付日期 / 备注 —— 这三样在商机里没有对应概念。
     *
     * @param opportunity 来源商机
     * @param cmd 转单补充信息，可为空
     * @return 新订单 id
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createFromOpportunity(FeCrmOpportunity opportunity, OpportunityConvertCmd cmd) {
        if (opportunity == null) {
            throw new ServiceException("商机信息不能为空");
        }
        Long id = IdWorker.getId();
        FeCrmOrder order = new FeCrmOrder();
        order.setId(id);
        order.setOrderNo(ORDER_NO_PREFIX + id);
        order.setOrderName(opportunity.getOppName());
        order.setCustomerId(opportunity.getCustomerId());
        order.setCustomerName(opportunity.getCustomerName());
        order.setOpportunityId(opportunity.getId());
        order.setOpportunityName(opportunity.getOppName());
        order.setAmount(opportunity.getAmount() == null ? BigDecimal.ZERO : opportunity.getAmount());
        order.setProducts(opportunity.getProducts() == null ? "[]" : opportunity.getProducts());
        order.setOrderStatus(OrderStatusEnum.UNSUBMITTED.getCode());
        order.setPayStatus(OrderPayStatusEnum.UNPAID.getCode());
        order.setDeliveryStatus(OrderDeliveryStatusEnum.UNDELIVERED.getCode());
        order.setOrderDate(cmd != null && cmd.getOrderDate() != null ? cmd.getOrderDate() : LocalDate.now());
        order.setDeliveryDate(cmd == null ? null : cmd.getDeliveryDate());
        order.setOwnerId(opportunity.getOwnerId());
        order.setOwnerName(opportunity.getOwnerName());
        order.setDeptId(opportunity.getDeptId());
        order.setTeam(opportunity.getTeam() == null ? "[]" : opportunity.getTeam());
        order.setRemark(cmd == null ? opportunity.getRemark() : cmd.getRemark());
        fillAuditFields(order);
        orderRepository.insert(order);
        return order.getId();
    }

    /**
     * 修改订单。
     * 20261026-chenweihua：先读出旧记录再逐字段覆盖，没传的字段保持原值 ——
     * 直接拿入参整行覆盖会把前端没提交的字段清空，而表单通常只提交可见字段。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(OrderCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("订单 id 不能为空");
        }
        FeCrmOrder order = requireExists(cmd.getId());
        // 安全整改（SEC-29-05）：编辑受数据范围约束
        assertScope(order);
        if (StringUtils.isNotBlank(cmd.getOrderName())) {
            order.setOrderName(cmd.getOrderName());
        }
        if (cmd.getCustomerId() != null) {
            order.setCustomerId(cmd.getCustomerId());
        }
        if (cmd.getCustomerName() != null) {
            order.setCustomerName(cmd.getCustomerName());
        }
        if (cmd.getOpportunityId() != null) {
            order.setOpportunityId(cmd.getOpportunityId());
        }
        if (cmd.getOpportunityName() != null) {
            order.setOpportunityName(cmd.getOpportunityName());
        }
        if (cmd.getAmount() != null) {
            order.setAmount(cmd.getAmount());
        }
        if (cmd.getProducts() != null) {
            order.setProducts(toJsonText(cmd.getProducts(), order.getProducts()));
        }
        if (StringUtils.isNotBlank(cmd.getOrderStatus())) {
            order.setOrderStatus(normalizeOrderStatus(cmd.getOrderStatus(), order.getOrderStatus()));
        }
        if (StringUtils.isNotBlank(cmd.getPayStatus())) {
            order.setPayStatus(normalizePayStatus(cmd.getPayStatus()));
        }
        if (StringUtils.isNotBlank(cmd.getDeliveryStatus())) {
            order.setDeliveryStatus(normalizeDeliveryStatus(cmd.getDeliveryStatus()));
        }
        if (cmd.getOrderDate() != null) {
            order.setOrderDate(cmd.getOrderDate());
        }
        if (cmd.getDeliveryDate() != null) {
            order.setDeliveryDate(cmd.getDeliveryDate());
        }
        if (cmd.getOwnerId() != null) {
            order.setOwnerId(cmd.getOwnerId());
        }
        if (cmd.getOwnerName() != null) {
            order.setOwnerName(cmd.getOwnerName());
        }
        if (cmd.getDeptId() != null) {
            order.setDeptId(cmd.getDeptId());
        }
        if (cmd.getTeam() != null) {
            order.setTeam(toJsonText(cmd.getTeam(), order.getTeam()));
        }
        if (cmd.getRemark() != null) {
            order.setRemark(cmd.getRemark());
        }
        order.setUpdateBy(currentUserId());
        orderRepository.update(order);
    }

    /**
     * 转移订单。
     *
     * <p>20261030-chenweihua（BP-09）：三件事必须一起做完，缺一件都是「转移了一半」：
     * <ol>
     *   <li>改归属：订单的负责人换人；</li>
     *   <li>留痕：转移原因落到订单备注与变更流水（fe_crm_biz_change_log）——
     *       只改归属不留原因，事后没人说得清这张单为什么到了别人手上；</li>
     *   <li>连带：原型勾选的关联记录（商机 / 回款 / 费用 / 发票）一起换负责人，
     *       不勾就不动 —— 勾了不生效等于骗人。</li>
     * </ol>
     *
     * @param id 订单 id
     * @param cmd 转移信息
     */
    @Transactional(rollbackFor = Exception.class)
    public void transfer(Long id, OrderTransferCmd cmd) {
        if (cmd == null || cmd.getOwnerId() == null) {
            throw new ServiceException("转移目标负责人不能为空");
        }
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("转移原因不能为空");
        }
        FeCrmOrder order = requireExists(id);
        // 安全整改（SEC-29-05）：转移会把他人订单改到任意 ownerId 名下
        assertScope(order);
        String oldOwnerName = order.getOwnerName();
        order.setOwnerId(cmd.getOwnerId());
        if (cmd.getOwnerName() != null) {
            order.setOwnerName(cmd.getOwnerName());
        }
        order.setRemark(appendTransferTrace(order.getRemark(), cmd.getReason(), cmd.getRemark()));
        order.setUpdateBy(currentUserId());
        orderRepository.update(order);

        transferRelatedRecords(order, cmd);

        BizChangeLogCmd logCmd = new BizChangeLogCmd();
        logCmd.setBizType("order");
        logCmd.setBizId(order.getId());
        logCmd.setBizName(order.getOrderName());
        logCmd.setOldValue(oldOwnerName);
        logCmd.setNewValue(order.getOwnerName());
        logCmd.setReason(cmd.getReason());
        logCmd.setOperatorId(currentUserId());
        logCmd.setOperatorName(order.getOwnerName());
        logCmd.setDeptId(order.getDeptId());
        bizChangeLogApplicationService.recordTransfer(logCmd);
    }

    /**
     * 按原型勾选的「选择类型」把关联记录一并转移。
     * 20261030-chenweihua（BP-09）：没勾选的类型一律不动。
     */
    private void transferRelatedRecords(FeCrmOrder order, OrderTransferCmd cmd) {
        List<String> types = cmd.getRelatedTypes();
        if (types == null || types.isEmpty()) {
            return;
        }
        for (String type : types) {
            if (type == null) {
                continue;
            }
            switch (type.trim()) {
                case "商机":
                    transferRelatedOpportunity(order, cmd);
                    break;
                case "回款":
                    transferRelatedPayments(order, cmd);
                    break;
                case "费用":
                    transferRelatedExpenses(order, cmd);
                    break;
                case "发票":
                    transferRelatedInvoices(order, cmd);
                    break;
                default:
                    // 未知类型直接忽略：原型选项是固定四项，不认识的类型不该让整次转移失败
                    break;
            }
        }
    }

    /** 连带转移来源商机 */
    private void transferRelatedOpportunity(FeCrmOrder order, OrderTransferCmd cmd) {
        if (order.getOpportunityId() == null) {
            return;
        }
        FeCrmOpportunity opportunity = opportunityRepository.selectById(order.getOpportunityId());
        if (opportunity == null) {
            return;
        }
        String oldOwnerName = opportunity.getOwnerName();
        opportunity.setOwnerId(cmd.getOwnerId());
        if (cmd.getOwnerName() != null) {
            opportunity.setOwnerName(cmd.getOwnerName());
        }
        opportunity.setUpdateBy(currentUserId());
        opportunityRepository.update(opportunity);
        recordOwnerChange("opportunity", opportunity.getId(), opportunity.getOppName(), oldOwnerName,
                opportunity.getOwnerName(), cmd.getReason());
    }

    /** 连带转移该订单下的回款单 */
    private void transferRelatedPayments(FeCrmOrder order, OrderTransferCmd cmd) {
        List<FeCrmPayment> payments = paymentRepository.selectList(new PaymentQuery().setOrderId(order.getId()));
        if (payments.isEmpty()) {
            return;
        }
        for (FeCrmPayment payment : payments) {
            String oldOwnerName = payment.getOwnerName();
            payment.setOwnerId(cmd.getOwnerId());
            if (cmd.getOwnerName() != null) {
                payment.setOwnerName(cmd.getOwnerName());
            }
            payment.setUpdateBy(currentUserId());
            recordOwnerChange("payment", payment.getId(), payment.getPaymentNo(), oldOwnerName,
                    payment.getOwnerName(), cmd.getReason());
        }
        paymentRepository.updateBatch(payments);
    }

    /** 连带转移该订单下的费用单 */
    private void transferRelatedExpenses(FeCrmOrder order, OrderTransferCmd cmd) {
        List<FeCrmExpense> expenses = expenseRepository.selectList(new ExpenseQuery().setOrderId(order.getId()));
        if (expenses.isEmpty()) {
            return;
        }
        for (FeCrmExpense expense : expenses) {
            String oldOwnerName = expense.getOwnerName();
            expense.setOwnerId(cmd.getOwnerId());
            if (cmd.getOwnerName() != null) {
                expense.setOwnerName(cmd.getOwnerName());
            }
            expense.setUpdateBy(currentUserId());
            recordOwnerChange("expense", expense.getId(), expense.getExpenseNo(), oldOwnerName,
                    expense.getOwnerName(), cmd.getReason());
        }
        expenseRepository.updateBatch(expenses);
    }

    /** 连带转移该订单下的发票 */
    private void transferRelatedInvoices(FeCrmOrder order, OrderTransferCmd cmd) {
        List<FeCrmInvoice> invoices = invoiceRepository.selectList(new InvoiceQuery().setOrderId(order.getId()));
        if (invoices.isEmpty()) {
            return;
        }
        for (FeCrmInvoice invoice : invoices) {
            String oldOwnerName = invoice.getOwnerName();
            invoice.setOwnerId(cmd.getOwnerId());
            if (cmd.getOwnerName() != null) {
                invoice.setOwnerName(cmd.getOwnerName());
            }
            invoice.setUpdateBy(currentUserId());
            recordOwnerChange("invoice", invoice.getId(), invoice.getInvoiceNo(), oldOwnerName,
                    invoice.getOwnerName(), cmd.getReason());
        }
        invoiceRepository.updateBatch(invoices);
    }

    /** 给关联记录写一条归属变更流水 */
    private void recordOwnerChange(String bizType, Long bizId, String bizName,
                                    String oldOwnerName, String newOwnerName, String reason) {
        BizChangeLogCmd logCmd = new BizChangeLogCmd();
        logCmd.setBizType(bizType);
        logCmd.setBizId(bizId);
        logCmd.setBizName(bizName);
        logCmd.setOldValue(oldOwnerName);
        logCmd.setNewValue(newOwnerName);
        logCmd.setReason(reason);
        logCmd.setOperatorId(currentUserId());
        bizChangeLogApplicationService.recordOwnerChange(logCmd);
    }

    /**
     * 逻辑删除订单。
     * 20261026-chenweihua：审批中和已通过不可删除 —— 审批通过的订单是营收与开票回款的依据，
     * 删掉之后订单金额与回款计划永久对不上；审批中的删了，审批单会变成查无此单的孤儿审批。
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmOrder order = requireExists(id);
        // 安全整改（SEC-29-05）：删除受数据范围约束，不能删他人订单
        assertScope(order);
        OrderStatusEnum current = OrderStatusEnum.ofCode(order.getOrderStatus());
        if (current == OrderStatusEnum.APPROVING || current == OrderStatusEnum.APPROVED) {
            throw new ServiceException("订单当前状态「"
                    + (current == null ? order.getOrderStatus() : current.getLabel()) + "」不允许删除");
        }
        orderRepository.deleteById(id);
    }

    /**
     * 提交审批。
     * 20261026-chenweihua：建审批单与把订单置审批中在同一个事务里 ——
     * 只建单不置状态的话，订单会一直停在「未提交」而审批单已在流转，
     * 审批人批完了，订单还是进不了下一步。
     *
     * @param id 订单 id
     * @return 新建的审批单 id
     */
    @Transactional(rollbackFor = Exception.class)
    public Long submit(Long id) {
        FeCrmOrder order = requireExists(id);
        // 安全整改（SEC-29-05）：提交审批会以订单归属人名义生成审批单（applicantId=ownerId），
        // 不校验范围等于替他人发起审批流程
        assertScope(order);
        OrderStatusEnum current = OrderStatusEnum.ofCode(order.getOrderStatus());
        if (current != OrderStatusEnum.UNSUBMITTED && current != OrderStatusEnum.RETURNED) {
            throw new ServiceException("订单当前状态「" + (current == null ? order.getOrderStatus() : current.getLabel())
                    + "」不允许提交审批");
        }
        if (findPendingApproval(order.getId()) != null) {
            throw new ServiceException("该订单已有待审批的审批单，请勿重复提交");
        }
        Long approvalId = IdWorker.getId();
        FeCrmApproval approval = new FeCrmApproval();
        approval.setId(approvalId);
        approval.setSerialNo(APPROVAL_NO_PREFIX + approvalId);
        approval.setBizType(ApprovalBizTypeEnum.ORDER.getCode());
        approval.setBizId(order.getId());
        approval.setBizName(order.getOrderName());
        approval.setBizAmount(order.getAmount());
        approval.setApplicantId(order.getOwnerId());
        approval.setApplicantName(order.getOwnerName());
        approval.setDeptId(order.getDeptId());
        approval.setStatus(ApprovalStatusEnum.APPROVING.getCode());
        approval.setApplyTime(LocalDateTime.now());
        approval.setFormData(buildOrderFormData(order));
        // 20261104-chenweihua（BP-04）：指派一级审批人（申请人所在部门负责人）。
        // 此前这一步整个缺位 —— 审批单不写 current_approver_id，
        // 于是「谁能审批」只看权限码，任何持 crm:order:approve 的人都能批任意订单。
        assignApprover(approval, order.getOwnerId(), order.getDeptId());
        fillApprovalAuditFields(approval);
        approvalRepository.insert(approval);

        order.setOrderStatus(OrderStatusEnum.APPROVING.getCode());
        order.setUpdateBy(currentUserId());
        orderRepository.update(order);

        // 20261104-chenweihua（BP-04）：写审批轨迹（订单动态区的第一条）
        recordFlow(order.getId(), approval.getId(), CrmFlowActionEnum.SUBMIT.getCode(),
                OrderStatusEnum.UNSUBMITTED.getCode(), OrderStatusEnum.APPROVING.getCode(), null);
        return approvalId;
    }

    /**
     * 转他人审批（BP-04）。
     *
     * <p>20261104-chenweihua：原型的阶段条有「1级审批 / 2级审批」两段，
     * 1 级审批人可以把单子转给 2 级审批人。此前页面上这个按钮是置灰的
     * （detailActions.ts 里写着「后端尚未提供」）。
     *
     * <p>转办只改「下一棒交给谁」，不改单据状态，也不产生审批结果 ——
     * 所以审批单仍是「审批中」，只是换了 current_approver。
     *
     * @param id 订单 id
     * @param cmd 新审批人与理由
     */
    @Transactional(rollbackFor = Exception.class)
    public void transferApproval(Long id, ApprovalTransferCmd cmd) {
        if (cmd == null || cmd.getApproverId() == null) {
            throw new ServiceException("转办审批人不能为空");
        }
        FeCrmOrder order = requireExists(id);
        OrderStatusEnum current = OrderStatusEnum.ofCode(order.getOrderStatus());
        if (current == null || !current.isApproving()) {
            throw new ServiceException("订单当前状态「" + (current == null ? order.getOrderStatus() : current.getLabel())
                    + "」不在审批中，不能转他人审批");
        }
        FeCrmApproval approval = findPendingApproval(order.getId());
        approvalActorGuard.assertCanApprove(approval, currentUserId(), "订单");
        if (cmd.getApproverId().equals(approval.getCurrentApproverId())) {
            throw new ServiceException("新审批人与当前审批人相同，无需转办");
        }
        Long previousApprover = approval.getCurrentApproverId();
        approval.setCurrentApproverId(cmd.getApproverId());
        approval.setCurrentApproverName(cmd.getApproverName() == null
                ? approverResolver.resolveApproverName(cmd.getApproverId()) : cmd.getApproverName());
        approval.setUpdateBy(currentUserId());
        approvalRepository.update(approval);

        String remark = cmd.getReason() == null || cmd.getReason().isBlank()
                ? null : "转办给 " + approval.getCurrentApproverName() + "：" + cmd.getReason();
        recordFlow(order.getId(), approval.getId(), CrmFlowActionEnum.TRANSFER.getCode(),
                OrderStatusEnum.APPROVING.getCode(), OrderStatusEnum.APPROVING.getCode(), remark);
        log.info("[CMR·订单] 审批转办：orderId={}, approvalId={}, 原审批人={}, 新审批人={}",
                order.getId(), approval.getId(), previousApprover, cmd.getApproverId());
    }

    /**
     * 单据详情（BP-04）：单据主体 + 状态 + 可执行动作 + 审批轨迹。
     *
     * @param id 订单 id
     * @return 详情
     */
    public CrmDocDetailVO docDetail(Long id) {
        FeCrmOrder order = requireExists(id);
        assertScope(order);
        CrmDocDetailCmd cmd = new CrmDocDetailCmd();
        cmd.setDomain(CrmDocDomainEnum.ORDER);
        cmd.setDocId(order.getId());
        cmd.setStatus(order.getOrderStatus());
        cmd.setDoc(order);
        cmd.setOwnerId(order.getOwnerId());
        FeCrmApproval pending = findPendingApproval(order.getId());
        cmd.setApprovalId(pending == null ? null : pending.getId());
        return docDetailApplicationService.build(cmd);
    }

    /**
     * 审批订单。
     * 20261026-chenweihua：审批单与订单一起改，审批结果编码与订单状态编码同源，
     * 所以「审批通过 → 订单已通过」不需要额外映射表。
     *
     * @param id 订单 id
     * @param cmd 审批动作
     */
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id, ApprovalActionCmd cmd) {
        FeCrmOrder order = requireExists(id);
        OrderStatusEnum current = OrderStatusEnum.ofCode(order.getOrderStatus());
        ApprovalActionEnum action = requireAction(cmd);
        // 20261104-chenweihua（BP-04）：「已通过」的订单可以被**驳回审批**
        // （原型的已通过变体里有「驳回审批」按钮，此前后端没有这条路径，
        //  页面上那个按钮是置灰的）。其余情况仍要求在审批中。
        boolean approvingNow = current != null && current.isApproving();
        boolean returningApproved = current == OrderStatusEnum.APPROVED
                && action == ApprovalActionEnum.RETURNED;
        if (!approvingNow && !returningApproved) {
            throw new ServiceException("订单当前状态「" + (current == null ? order.getOrderStatus() : current.getLabel())
                    + "」不能执行「" + action.getLabel() + "」");
        }
        FeCrmApproval approval = returningApproved ? findLatestApproval(order.getId()) : findPendingApproval(order.getId());
        // 20261104-chenweihua（BP-04）：审批人身份校验收敛到共享守卫。
        // 此前这段是订单域内联的「已配置则强制」—— 但提交时压根不写 currentApproverId，
        // 那段校验实际从未生效，「谁能审批」100% 只看权限码。
        approvalActorGuard.assertCanApprove(approval, currentUserId(), "订单");
        approval.setStatus(action.getCode());
        approval.setApproveTime(LocalDateTime.now());
        approval.setApproveRemark(cmd.getRemark());
        approval.setUpdateBy(currentUserId());
        approvalRepository.update(approval);

        order.setOrderStatus(action.getCode());
        order.setUpdateBy(currentUserId());
        orderRepository.update(order);

        // 20261104-chenweihua（BP-04）：写审批轨迹（订单动态区）
        recordFlow(order.getId(), approval.getId(), toFlowAction(action),
                current == null ? null : current.getCode(), action.getCode(), cmd.getRemark());
    }

    /**
     * 审批结果 → 轨迹动作。
     *
     * <p>20261104-chenweihua（BP-04）：审批结果编码（approved / rejected / returned）
     * 与轨迹动作编码（approve / reject / return）不是同一套词 ——
     * 前者说「结果落在哪个状态」，后者说「发生了什么动作」。
     */
    private String toFlowAction(ApprovalActionEnum action) {
        if (action == ApprovalActionEnum.APPROVED) {
            return CrmFlowActionEnum.APPROVE.getCode();
        }
        if (action == ApprovalActionEnum.REJECTED) {
            return CrmFlowActionEnum.REJECT.getCode();
        }
        return CrmFlowActionEnum.RETURN.getCode();
    }

    /**
     * 指派一级审批人（BP-04）。
     *
     * <p>20261104-chenweihua：按「申请人所在部门负责人」指派。
     * 宿主 {@code sys_dept.leader} 就是这个来源，没有就不指派（退回旧口径并告警）。
     */
    private void assignApprover(FeCrmApproval approval, Long applicantId, Long deptId) {
        Long approverId = approverResolver.resolveApproverId(applicantId, deptId);
        if (approverId == null) {
            return;
        }
        approval.setCurrentApproverId(approverId);
        approval.setCurrentApproverName(approverResolver.resolveApproverName(approverId));
    }

    /**
     * 写一条审批轨迹（BP-04）。
     *
     * <p>写轨迹失败不阻断主流程 —— 审批已经发生的事，不能因为记账失败被回滚。
     */
    private void recordFlow(Long orderId, Long approvalId, String action, String fromStatus, String toStatus, String remark) {
        CrmApprovalFlowCmd cmd = new CrmApprovalFlowCmd();
        cmd.setApprovalId(approvalId);
        cmd.setBizType(ApprovalBizTypeEnum.ORDER.getCode());
        cmd.setBizId(orderId);
        cmd.setAction(action);
        cmd.setFromStatus(fromStatus);
        cmd.setToStatus(toStatus);
        cmd.setRemark(remark);
        approvalFlowApplicationService.record(cmd);
    }

    /** 查这张订单当前在途的审批单，没有则返回 null */
    private FeCrmApproval findPendingApproval(Long orderId) {
        ApprovalQuery query = new ApprovalQuery()
                .setBizType(ApprovalBizTypeEnum.ORDER.getCode())
                .setBizId(orderId)
                .setStatus(ApprovalStatusEnum.APPROVING.getCode());
        List<FeCrmApproval> list = approvalRepository.selectList(query);
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * 查这张订单最近一次的审批单（不论状态）。
     *
     * <p>20261104-chenweihua（BP-04）：「驳回已通过的订单」要在**已出结果**的审批单上改状态，
     * findPendingApproval 只找审批中的，找不到。
     */
    private FeCrmApproval findLatestApproval(Long orderId) {
        ApprovalQuery query = new ApprovalQuery()
                .setBizType(ApprovalBizTypeEnum.ORDER.getCode())
                .setBizId(orderId);
        List<FeCrmApproval> list = approvalRepository.selectList(query);
        if (list.isEmpty()) {
            return null;
        }
        FeCrmApproval latest = list.get(0);
        LocalDateTime latestTime = latest.getApplyTime();
        for (FeCrmApproval item : list) {
            LocalDateTime time = item.getApplyTime();
            if (time != null && (latestTime == null || time.isAfter(latestTime))) {
                latest = item;
                latestTime = time;
            }
        }
        return latest;
    }

    /**
     * 订单表单快照。
     * 20261026-chenweihua：审批人看的是提交那一刻的订单内容，
     * 不是订单表当前值 —— 否则审批期间改了金额，批的是一个数、最终生效的是另一个数。
     */
    private String buildOrderFormData(FeCrmOrder order) {
        var form = JSONUtil.createObj();
        form.set("orderNo", order.getOrderNo());
        form.set("orderName", order.getOrderName());
        form.set("customerId", order.getCustomerId());
        form.set("customerName", order.getCustomerName());
        form.set("amount", order.getAmount());
        form.set("products", parseJson(order.getProducts()));
        form.set("orderDate", order.getOrderDate() == null ? null : order.getOrderDate().toString());
        form.set("payStatus", order.getPayStatus());
        form.set("deliveryStatus", order.getDeliveryStatus());
        form.set("remark", order.getRemark());
        return form.toString();
    }

    /** 审批动作校验：结果只认通过 / 否决 / 驳回 */
    private ApprovalActionEnum requireAction(ApprovalActionCmd cmd) {
        if (cmd == null || StringUtils.isBlank(cmd.getResult())) {
            throw new ServiceException("审批结果不能为空");
        }
        ApprovalActionEnum action = ApprovalActionEnum.ofCode(cmd.getResult());
        if (action == null) {
            throw new ServiceException("审批结果取值非法，只能是 approved / rejected / returned");
        }
        return action;
    }

    /**
     * 数据范围守卫：与客户/线索/商机域共用 {@link CrmScopeGuard} 一份口径。
     * 订单无公海语义，isPublicGetter 传 null。
     */
    private void assertScope(FeCrmOrder order) {
        CrmScopeGuard.assertScope(order, "订单",
                FeCrmOrder::getId,
                FeCrmOrder::getOwnerId,
                FeCrmOrder::getDeptId,
                null,
                FeCrmOrder::getTeam);
    }

    /** 按主键查，不存在抛业务异常 */
    private FeCrmOrder requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("订单 id 不能为空");
        }
        FeCrmOrder order = orderRepository.selectById(id);
        if (order == null) {
            throw new ServiceException("订单不存在或已删除");
        }
        return order;
    }

    /** 订单状态取值校验 */
    private String normalizeOrderStatus(String value, String fallback) {
        if (StringUtils.isBlank(value)) {
            return fallback;
        }
        OrderStatusEnum status = OrderStatusEnum.ofCode(value);
        if (status == null) {
            throw new ServiceException("订单状态取值非法：" + value);
        }
        return status.getCode();
    }

    /** 付款状态取值校验 */
    private String normalizePayStatus(String value) {
        if (StringUtils.isBlank(value)) {
            return OrderPayStatusEnum.UNPAID.getCode();
        }
        OrderPayStatusEnum status = OrderPayStatusEnum.ofCode(value);
        if (status == null) {
            throw new ServiceException("付款状态取值非法：" + value);
        }
        return status.getCode();
    }

    /** 交付状态取值校验 */
    private String normalizeDeliveryStatus(String value) {
        if (StringUtils.isBlank(value)) {
            return OrderDeliveryStatusEnum.UNDELIVERED.getCode();
        }
        OrderDeliveryStatusEnum status = OrderDeliveryStatusEnum.ofCode(value);
        if (status == null) {
            throw new ServiceException("交付状态取值非法：" + value);
        }
        return status.getCode();
    }

    /**
     * jsonb 值转库里的 JSON 文本。
     * 20261026-chenweihua：前端可能提交数组也可能提交 JSON 文本，
     * 这里统一成文本入库；提交不了结构化内容时直接报错，不要把半截内容静默存进去。
     */
    private String toJsonText(Object value, String defaultText) {
        if (value == null) {
            return defaultText;
        }
        if (value instanceof String text) {
            return StringUtils.isBlank(text) ? defaultText : text;
        }
        try {
            return JSONUtil.toJsonStr(value);
        } catch (Exception e) {
            log.warn("jsonb 内容序列化失败：{}", e.getMessage());
            throw new ServiceException("明细内容格式不正确");
        }
    }

    /** 解析库里的 JSON 文本，解析不了就原样返回 */
    private Object parseJson(String text) {
        if (StringUtils.isBlank(text)) {
            return null;
        }
        try {
            return JSONUtil.parse(text);
        } catch (Exception e) {
            return text;
        }
    }

    /**
     * 转移痕迹追加到订单备注末尾。
     * 20261030-chenweihua（BP-09）：原因既进变更流水，也进备注 ——
     * 流水的查询接口是后加的，而备注在订单列表页就能看到，
     * 两处都留是为了「谁在什么时候把这张单转走了、为什么」随手能查出来。
     */
    private String appendTransferTrace(String remark, String reason, String extraRemark) {
        StringBuilder builder = new StringBuilder();
        if (StringUtils.isNotBlank(remark)) {
            builder.append(remark).append('\n');
        }
        builder.append(TRANSFER_TRACE_PREFIX).append(reason);
        if (StringUtils.isNotBlank(extraRemark)) {
            builder.append('\n').append(extraRemark);
        }
        return builder.toString();
    }

    /** 落库前的审计字段 */
    private void fillAuditFields(FeCrmOrder order) {        Long current = currentUserId();
        order.setCreateBy(current);
        order.setUpdateBy(current);
        order.setDelFlag("0");
        order.setVersion(0);
    }

    /** 落库前的审计字段 */
    private void fillApprovalAuditFields(FeCrmApproval approval) {
        Long current = currentUserId();
        approval.setCreateBy(current);
        approval.setUpdateBy(current);
        approval.setDelFlag("0");
        approval.setVersion(0);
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
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>20261026-chenweihua：口径统一交给 {@link CrmDataScopeResolver} 解析 ——
     * 各域各写一遍必然分叉（客户域收敛了、订单域没收敛），
     * 分叉在界面上表现为「某些页面看得到别人的数据、某些看不到」，极难定位。
     */
    private void applyOwnerScope(OrderQuery query) {
        if (query == null) {
            return;
        }
        CrmDataScopeResolver.resolve(
                query.getScope(),
                query::getOwnerId,
                query::setOwnerId,
                query::getDeptId,
                query::setDeptId,
                null,
                null,
                true,
                true);
    }

    /**
     * 置顶 / 取消置顶（BP-14）。
     *
     * <p>20261105-chenweihua：原型的行内动作与底栏「更多操作」都有「置顶 / 置顶记录」，
     * 此前库里没有置顶字段，前端只能如实提示「后端未接入」——
     * 现在补上：置顶是列表位置标记，**置顶的记录在列表里排最前**（排序口径见迁移 V20261105_01）。
     *
     * <p>数据范围与该域其它写操作一致：置顶动作与「编辑资料」同样受可见范围约束，
     * 不能改到看不见的记录上。
     *
     * @param ids 待置顶的记录主键
     * @param top true 置顶 / false 取消置顶
     * @return 影响行数
     */
    @Transactional(rollbackFor = Exception.class)
    public int setTop(List<Long> ids, Boolean top) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请先选择要置顶的记录");
        }
        if (top == null) {
            throw new ServiceException("置顶状态不能为空");
        }
        List<FeCrmOrder> rows = orderRepository.selectByIds(ids);
        if (rows.isEmpty()) {
            throw new ServiceException("选中的记录不存在或已删除");
        }
        for (FeCrmOrder row : rows) {
            assertScope(row);
        }
        return orderRepository.updateTopFlag(ids, CrmFlagSupport.toFlag(top));
    }


}

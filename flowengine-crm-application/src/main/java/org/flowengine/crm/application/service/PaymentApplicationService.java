package org.flowengine.crm.application.service;

import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.application.cmd.CrmApprovalFlowCmd;
import org.flowengine.crm.application.cmd.CrmDocDetailCmd;
import org.flowengine.crm.application.cmd.FinanceApproveCmd;
import org.flowengine.crm.application.cmd.PaymentCmd;
import org.flowengine.crm.application.support.CrmApprovalActorGuard;
import org.flowengine.crm.application.support.CrmApproverResolver;
import org.flowengine.crm.application.support.CrmFinanceSupport;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.application.support.FinanceUserSupport;
import org.flowengine.crm.api.vo.CrmDocDetailVO;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.entity.FeCrmOrder;
import org.flowengine.crm.domain.entity.FeCrmPayment;
import org.flowengine.crm.domain.entity.FeCrmPaymentPlan;
import org.flowengine.crm.domain.enums.CrmDocDomainEnum;
import org.flowengine.crm.domain.enums.CrmFlowActionEnum;
import org.flowengine.crm.domain.enums.FinanceApprovalStatusEnum;
import org.flowengine.crm.domain.enums.PaymentMethodEnum;
import org.flowengine.crm.domain.enums.PaymentPlanStatusEnum;
import org.flowengine.crm.domain.query.PaymentPlanQuery;
import org.flowengine.crm.domain.query.PaymentQuery;
import org.flowengine.crm.domain.repository.FeCrmApprovalRepository;
import org.flowengine.crm.domain.repository.FeCrmOrderRepository;
import org.flowengine.crm.domain.repository.FeCrmPaymentPlanRepository;
import org.flowengine.crm.domain.repository.FeCrmPaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.flowengine.crm.domain.support.CrmFlagSupport;

/**
 * 回款单应用服务。
 * 20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>。
 *
 * <p><b>数据权限口径</b>：回款单是 owner 类资源（契约 §2.2），
 * 列表查询默认收敛到当前登录人；显式传 ownerId 才放行指定人。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmPaymentApplicationService")
@RequiredArgsConstructor
public class PaymentApplicationService {

    private final FeCrmPaymentRepository paymentRepository;

    private final FeCrmPaymentPlanRepository paymentPlanRepository;

    private final FeCrmApprovalRepository approvalRepository;

    /**
     * 订单仓储（BP-11）。
     * 20261030-chenweihua：回款单的「订单总金额」「归属部门」「回款类型」都取自订单，
     * 应用层只注入 Repository 端口，不碰持久化实现。
     */
    private final FeCrmOrderRepository orderRepository;

    /**
     * 财务聚合列回填（BP-11）。
     * 20261030-chenweihua：订单总金额 / 逾期状态 / 逾期天数不在回款单表里，
     * 按本页 order_id 一次性取回，不逐行回查。
     */
    private final CrmFinanceSupport financeSupport;

    /**
     * 20261104-chenweihua（BP-04）：审批动作流水。
     * 回款单详情页的动态区此前只有前端硬拼的两条（已提交 / 审批结果），现在由这里写的轨迹渲染。
     */
    private final CrmApprovalFlowApplicationService approvalFlowApplicationService;

    /** 20261104-chenweihua（BP-04）：统一单据详情（状态 + 可执行动作 + 审批轨迹） */
    private final CrmDocDetailApplicationService docDetailApplicationService;

    /** 20261104-chenweihua（BP-04）：审批人指派（部门负责人 = 一级审批人） */
    private final CrmApproverResolver approverResolver;

    /** 20261104-chenweihua（BP-04）：审批越权守卫（已指派 ⇒ 必须是指派人） */
    private final CrmApprovalActorGuard approvalActorGuard;

    /** 审批单的业务类型：回款 */
    private static final String BIZ_TYPE_PAYMENT = "payment";

    /** 回款类型：全款回款 */
    private static final String PAYMENT_TYPE_FULL = "full";

    /** 回款类型：部分回款 */
    private static final String PAYMENT_TYPE_PARTIAL = "partial";

    private static final int MAX_PAGE_SIZE = 200;

    private static final int DEFAULT_PAGE_SIZE = 10;

    public PageResult<FeCrmPayment> page(int pageNum, int pageSize, PaymentQuery query) {
        PaymentQuery effective = prepareQuery(query);
        PageResult<FeCrmPayment> result = paymentRepository.selectPage(normalizePageNum(pageNum),
                normalizePageSize(pageSize), effective);
        financeSupport.fillPaymentAggregates(result.getRows());
        return result;
    }

    public List<FeCrmPayment> list(PaymentQuery query) {
        PaymentQuery effective = prepareQuery(query);
        List<FeCrmPayment> rows = paymentRepository.selectList(effective);
        List<FeCrmPayment> limited = rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
        financeSupport.fillPaymentAggregates(limited);
        return limited;
    }

    public FeCrmPayment detail(Long id) {
        FeCrmPayment exist = requireExists(id);
        financeSupport.fillPaymentAggregates(List.of(exist));
        return exist;
    }

    /**
     * 单据详情（BP-04）：单据主体 + 当前状态 + 可执行动作 + 审批轨迹。
     *
     * <p>20261104-chenweihua（BP-04）：原先页面要自己调「回款单 + 审批单 + 轨迹」三四个接口，
     * 再在前端拼「现在能做什么」；这里一次给全，状态与动作的判定口径与服务端一致。
     *
     * @param id 回款单 id
     * @return 详情
     */
    public CrmDocDetailVO docDetail(Long id) {
        FeCrmPayment payment = requireExists(id);
        // 20261104-chenweihua（BP-04）：聚合列（逾期状态 / 逾期天数 / 订单金额）跟 detail() 一样要补 ——
        // 页面改走详情端点取单据主体后，漏了这一步这些列就会空掉。
        financeSupport.fillPaymentAggregates(List.of(payment));
        CrmDocDetailCmd cmd = new CrmDocDetailCmd();
        cmd.setDomain(CrmDocDomainEnum.PAYMENT);
        cmd.setDocId(payment.getId());
        cmd.setStatus(payment.getStatus());
        cmd.setDoc(payment);
        cmd.setOwnerId(payment.getOwnerId());
        cmd.setApprovalId(payment.getApprovalId());
        return docDetailApplicationService.build(cmd);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(PaymentCmd cmd) {
        validateForCreate(cmd);
        FeCrmPayment payment = new FeCrmPayment();
        payment.setPaymentNo(cmd.getPaymentNo());
        payment.setCustomerId(cmd.getCustomerId());
        payment.setCustomerName(cmd.getCustomerName());
        payment.setOrderId(cmd.getOrderId());
        payment.setOrderNo(cmd.getOrderNo());
        payment.setAmount(cmd.getAmount());
        payment.setPaymentDate(cmd.getPaymentDate());
        payment.setMethod(StringUtils.isNotBlank(cmd.getMethod())
                ? cmd.getMethod() : PaymentMethodEnum.TRANSFER.getCode());
        // 草稿态：新建的单据还没提交审批，此时允许改、允许删
        payment.setStatus(FinanceApprovalStatusEnum.UNSUBMITTED.getCode());
        payment.setOwnerId(cmd.getOwnerId() != null ? cmd.getOwnerId() : FinanceUserSupport.currentUserId());
        payment.setOwnerName(StringUtils.isNotBlank(cmd.getOwnerName())
                ? cmd.getOwnerName() : FinanceUserSupport.currentUserName());
        payment.setRemark(cmd.getRemark());
        payment.setDelFlag("0");
        // 20261030-chenweihua（BP-11）：归属部门取所属订单的部门；回款类型按「本笔金额 vs 订单总金额」判定
        FeCrmOrder order = cmd.getOrderId() != null ? orderRepository.selectById(cmd.getOrderId()) : null;
        payment.setDeptId(resolveDeptId(order));
        payment.setPaymentType(resolvePaymentType(order, cmd.getAmount()));
        return paymentRepository.insert(payment);
    }

    /**
     * 修改回款单。
     * 20261026-chenweihua：只有审批中的单据允许改 ——
     * 审批通过后金额即成为账实依据，中途改动会让「审批过的金额」与「现在的金额」对不上。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(PaymentCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("回款单 id 不能为空");
        }
        FeCrmPayment exist = requireExists(cmd.getId());
        FinanceApprovalStatusEnum docStatus = FinanceApprovalStatusEnum.ofCode(exist.getStatus());
        if (docStatus == null || !docStatus.isEditable()) {
            throw new ServiceException("回款单当前状态「"
                    + (docStatus == null ? exist.getStatus() : docStatus.getLabel()) + "」不允许修改");
        }
        if (StringUtils.isNotBlank(cmd.getPaymentNo())) {
            exist.setPaymentNo(cmd.getPaymentNo());
        }
        if (cmd.getCustomerId() != null) {
            exist.setCustomerId(cmd.getCustomerId());
        }
        if (cmd.getCustomerName() != null) {
            exist.setCustomerName(cmd.getCustomerName());
        }
        if (cmd.getOrderId() != null) {
            exist.setOrderId(cmd.getOrderId());
        }
        if (cmd.getOrderNo() != null) {
            exist.setOrderNo(cmd.getOrderNo());
        }
        if (cmd.getAmount() != null) {
            exist.setAmount(cmd.getAmount());
        }
        if (cmd.getPaymentDate() != null) {
            exist.setPaymentDate(cmd.getPaymentDate());
        }
        if (StringUtils.isNotBlank(cmd.getMethod())) {
            exist.setMethod(cmd.getMethod());
        }
        if (cmd.getOwnerId() != null) {
            exist.setOwnerId(cmd.getOwnerId());
        }
        if (cmd.getOwnerName() != null) {
            exist.setOwnerName(cmd.getOwnerName());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        paymentRepository.update(exist);
    }

    /**
     * 逻辑删除回款单。
     * 20261026-chenweihua：已审批过的单据不删 ——
     * 审批通过的回款是财务凭证，删掉之后计划金额与实收金额永久对不上。
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmPayment exist = requireExists(id);
        FinanceApprovalStatusEnum docStatus = FinanceApprovalStatusEnum.ofCode(exist.getStatus());
        if (docStatus == null || !docStatus.isEditable()) {
            throw new ServiceException("回款单当前状态「"
                    + (docStatus == null ? exist.getStatus() : docStatus.getLabel()) + "」不允许删除");
        }
        paymentRepository.deleteById(id);
    }

    /**
     * 提交审批。
     * 20261026-chenweihua：审批单与业务单据同事务写入 ——
     * 只建审批单不更新回款单（或反之）会留下「有审批无单据 / 有单据无审批」的孤儿数据，
     * 审批中心点进去什么都看不到。
     */
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id) {
        FeCrmPayment payment = requireExists(id);
        FinanceApprovalStatusEnum docStatus = FinanceApprovalStatusEnum.ofCode(payment.getStatus());
        if (docStatus == null || !docStatus.isSubmittable()) {
            throw new ServiceException("回款单当前状态「"
                    + (docStatus == null ? payment.getStatus() : docStatus.getLabel()) + "」不允许提交审批");
        }
        FeCrmApproval approval = new FeCrmApproval();
        // 单号即审批流水号：单据本身唯一，避免再维护一套编号规则
        approval.setSerialNo(payment.getPaymentNo());
        approval.setBizType(BIZ_TYPE_PAYMENT);
        approval.setBizId(payment.getId());
        approval.setBizName(payment.getCustomerName());
        approval.setBizAmount(payment.getAmount());
        // 20261103-chenweihua（BP-03）：写表单快照 ——
        // 审批列表《回款审批》页的「关联订单 / 回款日期 / 回款期次 / 付款方式」四列取自快照，
        // 此前这里什么都不写，那四列在页面上永远是「—」。
        approval.setFormData(buildPaymentFormData(payment));
        approval.setApplicantId(FinanceUserSupport.currentUserId());
        approval.setApplicantName(FinanceUserSupport.currentUserName());
        approval.setDeptId(FinanceUserSupport.currentDeptId());
        approval.setStatus(FinanceApprovalStatusEnum.APPROVING.getCode());
        approval.setApplyTime(LocalDateTime.now());
        // 20261104-chenweihua（BP-04）：指派一级审批人（申请人所在部门负责人）。
        // 此前这一步整个缺位 —— 审批单不写 current_approver_id，
        // 于是「谁能审批」只看权限码，任何持 crm:payment:approve 的人都能批任意回款单。
        assignApprover(approval, FinanceUserSupport.currentUserId(), payment.getDeptId());
        Long approvalId = approvalRepository.insert(approval);

        payment.setApprovalId(approvalId);
        payment.setStatus(FinanceApprovalStatusEnum.APPROVING.getCode());
        // 20261030-chenweihua（BP-11）：提交时间 = 单据提交进入审批的时刻（不回填历史单据，没有就是没有）
        payment.setApplyTime(LocalDateTime.now());
        paymentRepository.update(payment);

        // 20261104-chenweihua（BP-04）：写审批轨迹（回款单动态区的第一条）
        // fromStatus 取提交前的真实状态：草稿是 unsubmitted，被否决/被驳回/被撤销后重提是 rejected/returned/revoked
        recordFlow(payment.getId(), approvalId, CrmFlowActionEnum.SUBMIT.getCode(),
                docStatus.getCode(), FinanceApprovalStatusEnum.APPROVING.getCode(), null);
    }

    /**
     * 回款单表单快照（BP-03）。
     *
     * <p>20261103-chenweihua：审批人看的是提交那一刻的回款单内容，不是回款表当前值。
     * 键名与前端《回款审批》页的列定义一一对应（approvalMeta.ts）。
     */
    private String buildPaymentFormData(FeCrmPayment payment) {
        var form = JSONUtil.createObj();
        form.set("orderName", payment.getOrderNo());
        form.set("customerName", payment.getCustomerName());
        form.set("paymentDate", payment.getPaymentDate() == null ? null : payment.getPaymentDate().toString());
        form.set("paymentTerm", payment.getPeriod());
        form.set("payMethod", payment.getMethod());
        form.set("amount", payment.getAmount());
        return form.toString();
    }

    /**
     * 审批。
     * 20261026-chenweihua：审批单与业务单据状态保持一致（契约 §3.6 同一套取值），
     * 审批通过时顺带把金额记入回款计划，否则「回款了但计划还是待回款」永远对不上账。
     */
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id, FinanceApproveCmd cmd) {
        FinanceApprovalStatusEnum target = parseResult(cmd);
        FeCrmPayment payment = requireExists(id);
        if (!FinanceApprovalStatusEnum.APPROVING.getCode().equals(payment.getStatus())) {
            throw new ServiceException("回款单不处于审批中状态，不能审批");
        }
        // 20261104-chenweihua（BP-04）：审批人身份校验收敛到共享守卫。
        // 财务域此前压根没有这一步，而提交时也不写 currentApproverId ——
        // 「谁能审批」100% 只看权限码，任何持 crm:payment:approve 的人都能批任意回款单。
        FeCrmApproval approval = findApproval(payment.getApprovalId());
        approvalActorGuard.assertCanApprove(approval, FinanceUserSupport.currentUserId(), "回款单");
        payment.setStatus(target.getCode());
        // 20261030-chenweihua（BP-11）：审批时间 = 本次审批动作发生的时刻
        payment.setApproveTime(LocalDateTime.now());
        if (target == FinanceApprovalStatusEnum.APPROVED) {
            // 先冲抵回款计划（顺带定出回款期次），再一次落库 ——
            // 先落库再冲抵会让回款单的期次停在空值上，与计划对不上
            applyToPaymentPlans(payment);
        }
        paymentRepository.update(payment);

        syncApproval(payment.getApprovalId(), target.getCode(), cmd.getRemark());

        // 20261104-chenweihua（BP-04）：写审批轨迹（回款单动态区）
        recordFlow(payment.getId(), payment.getApprovalId(), toFlowAction(target),
                FinanceApprovalStatusEnum.APPROVING.getCode(), target.getCode(), cmd.getRemark());
    }

    /**
     * 把回款金额记入回款计划。
     * 20261026-chenweihua：一个订单可能有多笔计划，按计划日期从早到晚依次冲抵，
     * 而不是把整笔金额同时加到所有计划上 —— 同时加会让已收金额凭空翻倍。
     */
    private void applyToPaymentPlans(FeCrmPayment payment) {
        if (payment.getOrderId() == null) {
            return;
        }
        PaymentPlanQuery query = new PaymentPlanQuery();
        query.setOrderId(payment.getOrderId());
        if (payment.getCustomerId() != null) {
            query.setCustomerId(payment.getCustomerId());
        }
        List<FeCrmPaymentPlan> plans = new ArrayList<>(paymentPlanRepository.selectList(query));
        if (plans.isEmpty()) {
            log.warn("回款单 {} 未匹配到回款计划，金额未计入计划", payment.getPaymentNo());
            return;
        }
        plans.sort(Comparator.comparing(FeCrmPaymentPlan::getPlanDate,
                Comparator.nullsLast(Comparator.<LocalDate>naturalOrder())));

        BigDecimal remaining = payment.getAmount() == null ? BigDecimal.ZERO : payment.getAmount();
        for (FeCrmPaymentPlan plan : plans) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal planAmount = plan.getPlanAmount() == null ? BigDecimal.ZERO : plan.getPlanAmount();
            BigDecimal received = plan.getReceivedAmount() == null ? BigDecimal.ZERO : plan.getReceivedAmount();
            BigDecimal capacity = planAmount.subtract(received);
            if (capacity.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal add = remaining.min(capacity);
            BigDecimal newReceived = received.add(add);
            plan.setReceivedAmount(newReceived);
            plan.setStatus(newReceived.compareTo(planAmount) >= 0
                    ? PaymentPlanStatusEnum.RECEIVED.getCode()
                    : PaymentPlanStatusEnum.PARTIAL.getCode());
            paymentPlanRepository.update(plan);
            // 20261030-chenweihua（BP-11）：回款期次 = 本笔回款冲抵到的第一个期次的序号。
            // 一笔回款可能冲抵多个期次，取最先冲抵的那个 —— 后面的期次是这笔钱的延续，不是它的期次。
            if (payment.getPeriod() == null && plan.getPeriod() != null) {
                payment.setPeriod(plan.getPeriod());
            }
            remaining = remaining.subtract(add);
        }
    }

    /** 同步审批单状态；审批单缺失只告警不抛错，单据状态已是权威结果 */
    private void syncApproval(Long approvalId, String status, String remark) {
        if (approvalId == null) {
            return;
        }
        FeCrmApproval approval = approvalRepository.selectById(approvalId);
        if (approval == null) {
            log.warn("审批单 {} 不存在，无法同步状态", approvalId);
            return;
        }
        approval.setStatus(status);
        approval.setApproveTime(LocalDateTime.now());
        approval.setApproveRemark(remark);
        approvalRepository.update(approval);
    }

    /**
     * 解析审批结果。
     * 20261026-chenweihua：契约 §4.3 的 result 取值是 approved/rejected/returned，
     * 但前端按钮习惯用 approve/reject 这类动词 —— 两种写法都收，
     * 省得因为一个词尾差异让审批按钮整体不可用。
     */
    private FinanceApprovalStatusEnum parseResult(FinanceApproveCmd cmd) {
        if (cmd == null || StringUtils.isBlank(cmd.getResult())) {
            throw new ServiceException("审批结果不能为空");
        }
        String result = cmd.getResult().trim();
        FinanceApprovalStatusEnum target = FinanceApprovalStatusEnum.ofCode(result);
        if (target != null) {
            return target;
        }
        switch (result) {
            case "approve" -> {
                return FinanceApprovalStatusEnum.APPROVED;
            }
            case "reject" -> {
                return FinanceApprovalStatusEnum.REJECTED;
            }
            case "return" -> {
                return FinanceApprovalStatusEnum.RETURNED;
            }
            case "revoke" -> {
                return FinanceApprovalStatusEnum.REVOKED;
            }
            default -> throw new ServiceException("审批结果取值非法：" + result);
        }
    }

    /**
     * 指派一级审批人（BP-04）。
     *
     * <p>20261104-chenweihua（BP-04）：按「申请人所在部门负责人」指派。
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
     * <p>20261104-chenweihua（BP-04）：写轨迹失败不阻断主流程 ——
     * 审批已经发生的事，不能因为记账失败被回滚。
     */
    private void recordFlow(Long docId, Long approvalId, String action, String fromStatus, String toStatus, String remark) {
        CrmApprovalFlowCmd cmd = new CrmApprovalFlowCmd();
        cmd.setApprovalId(approvalId);
        cmd.setBizType(CrmDocDomainEnum.PAYMENT.getCode());
        cmd.setBizId(docId);
        cmd.setAction(action);
        cmd.setFromStatus(fromStatus);
        cmd.setToStatus(toStatus);
        cmd.setRemark(remark);
        approvalFlowApplicationService.record(cmd);
    }

    /**
     * 审批结果 → 轨迹动作。
     *
     * <p>20261104-chenweihua（BP-04）：审批结果编码（approved / rejected / returned）
     * 与轨迹动作编码（approve / reject / return）不是同一套词 ——
     * 前者说「结果落在哪个状态」，后者说「发生了什么动作」。
     *
     * <p>动作按 {@code parseResult} 归一化后的枚举判定：前端按钮习惯用动词写法
     * （approve / reject / return / revoke），归一化后才是同一套状态码。
     */
    private String toFlowAction(FinanceApprovalStatusEnum target) {
        if (target == FinanceApprovalStatusEnum.APPROVED) {
            return CrmFlowActionEnum.APPROVE.getCode();
        }
        if (target == FinanceApprovalStatusEnum.REJECTED) {
            return CrmFlowActionEnum.REJECT.getCode();
        }
        if (target == FinanceApprovalStatusEnum.RETURNED) {
            return CrmFlowActionEnum.RETURN.getCode();
        }
        return CrmFlowActionEnum.REVOKE.getCode();
    }

    /** 查审批单；没有 id 或单据不存在时返回 null */
    private FeCrmApproval findApproval(Long approvalId) {
        if (approvalId == null) {
            return null;
        }
        return approvalRepository.selectById(approvalId);
    }

    /**
     * 存在性 + 数据范围校验：不存在抛业务异常，越权抛 403。
     *
     * <p>20261106-chenweihua（审计 B1，CWE-639）：这一句原本只做 {@code selectById}，
     * 而 detail / update / remove / submit / approve / docDetail 全部经过这里 ——
     * 列表按数据范围收敛了，按 id 的单条操作却任何登录用户都能读能改：
     * 有 {@code crm:payment:edit} 权限的成员改别人的回款单，接口照返 200。
     * 回款单金额、合同、开票信息属于敏感财务数据，读越权即泄露。
     *
     * <p>收敛在唯一入口上加守卫，而不是在六个方法里各加一遍：
     * 后者一定会漏掉下一个新增的方法（客户/线索/商机/订单四个服务此前是逐方法加，
     * 这里直接用最窄的那一层）。口径与列表由同一套 {@link CrmScopeGuard} 判定，
     * 不会出现「列表点得进、详情 403」。回款单没有公海与协作人语义，两个 getter 传 null。
     */
    private FeCrmPayment requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("回款单 id 不能为空");
        }
        FeCrmPayment exist = paymentRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("回款单不存在或已删除");
        }
        CrmScopeGuard.assertScope(exist, "回款单",
                FeCrmPayment::getId,
                FeCrmPayment::getOwnerId,
                FeCrmPayment::getDeptId,
                null,
                null);
        return exist;
    }

    /** 新建校验：单号、金额、回款日期必填，金额必须为正 */
    private void validateForCreate(PaymentCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("回款单信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getPaymentNo())) {
            throw new ServiceException("回款单号不能为空");
        }
        if (cmd.getAmount() == null) {
            throw new ServiceException("回款金额不能为空");
        }
        if (cmd.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("回款金额必须大于 0");
        }
        if (cmd.getPaymentDate() == null) {
            throw new ServiceException("回款日期不能为空");
        }
    }

    /**
     * 列表查询前的准备：数据范围收敛 + 逾期状态的两步查询。
     *
     * <p>20261030-chenweihua（BP-11）：口径收在 {@link CrmFinanceSupport}，
     * 应用服务与导出取数共用同一份 —— 口径分叉的表现是
     * 「页面上筛出来的和导出来的不一样」，极难定位。
     */
    private PaymentQuery prepareQuery(PaymentQuery query) {
        return financeSupport.preparePaymentQuery(query);
    }

    /**
     * 归属部门：所属订单的归属部门；没有订单时取当前登录人的部门。
     *
     * <p>20261030-chenweihua（BP-11）：口径与历史数据回填（迁移 14）一致，
     * 否则新老单据在「下属」页签里会分属两个口径。
     */
    private Long resolveDeptId(FeCrmOrder order) {
        if (order != null && order.getDeptId() != null) {
            return order.getDeptId();
        }
        return FinanceUserSupport.currentDeptId();
    }

    /**
     * 回款类型：本次回款金额 ≥ 订单总金额 记全款(full)，否则记部分(partial)。
     *
     * <p>20261030-chenweihua（BP-11）：口径与历史数据回填一致。
     * 没挂订单的回款单判不出类型，留空由页面显示「—」—— 硬猜一个类型是谎报业务事实。
     */
    private String resolvePaymentType(FeCrmOrder order, BigDecimal amount) {
        if (order == null || order.getAmount() == null || amount == null) {
            return null;
        }
        return amount.compareTo(order.getAmount()) >= 0 ? PAYMENT_TYPE_FULL : PAYMENT_TYPE_PARTIAL;
    }

    private int normalizePageSize(int pageSize) {
        if (pageSize <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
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
        List<FeCrmPayment> rows = paymentRepository.selectByIds(ids);
        if (rows.isEmpty()) {
            throw new ServiceException("选中的记录不存在或已删除");
        }
        // 逐条校验，任一条越权即整体拒绝（不做「跳过越权项」的静默降级）：
        // 上面的注释承诺「与编辑资料同样受可见范围约束」，批量这条路以前并没有真的约束
        rows.forEach(row -> CrmScopeGuard.assertScope(row, "回款单",
                FeCrmPayment::getId,
                FeCrmPayment::getOwnerId,
                FeCrmPayment::getDeptId,
                null,
                null));
        return paymentRepository.updateTopFlag(ids, CrmFlagSupport.toFlag(top));
    }


}

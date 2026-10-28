package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.application.cmd.FinanceApproveCmd;
import org.flowengine.crm.application.cmd.PaymentCmd;
import org.flowengine.crm.application.support.FinanceUserSupport;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.entity.FeCrmPayment;
import org.flowengine.crm.domain.entity.FeCrmPaymentPlan;
import org.flowengine.crm.domain.enums.FinanceApprovalStatusEnum;
import org.flowengine.crm.domain.enums.PaymentMethodEnum;
import org.flowengine.crm.domain.enums.PaymentPlanStatusEnum;
import org.flowengine.crm.domain.query.PaymentPlanQuery;
import org.flowengine.crm.domain.query.PaymentQuery;
import org.flowengine.crm.domain.repository.FeCrmApprovalRepository;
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

    /** 审批单的业务类型：回款 */
    private static final String BIZ_TYPE_PAYMENT = "payment";

    private static final int MAX_PAGE_SIZE = 200;

    private static final int DEFAULT_PAGE_SIZE = 10;

    public PageResult<FeCrmPayment> page(int pageNum, int pageSize, PaymentQuery query) {
        return paymentRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                withOwnerScope(query));
    }

    public List<FeCrmPayment> list(PaymentQuery query) {
        List<FeCrmPayment> rows = paymentRepository.selectList(withOwnerScope(query));
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
    }

    public FeCrmPayment detail(Long id) {
        return requireExists(id);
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
        approval.setApplicantId(FinanceUserSupport.currentUserId());
        approval.setApplicantName(FinanceUserSupport.currentUserName());
        approval.setDeptId(FinanceUserSupport.currentDeptId());
        approval.setStatus(FinanceApprovalStatusEnum.APPROVING.getCode());
        approval.setApplyTime(LocalDateTime.now());
        Long approvalId = approvalRepository.insert(approval);

        payment.setApprovalId(approvalId);
        payment.setStatus(FinanceApprovalStatusEnum.APPROVING.getCode());
        paymentRepository.update(payment);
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
        payment.setStatus(target.getCode());
        paymentRepository.update(payment);

        syncApproval(payment.getApprovalId(), target.getCode(), cmd.getRemark());
        if (target == FinanceApprovalStatusEnum.APPROVED) {
            applyToPaymentPlans(payment);
        }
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

    /** 存在性校验：不存在抛业务异常 */
    private FeCrmPayment requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("回款单 id 不能为空");
        }
        FeCrmPayment exist = paymentRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("回款单不存在或已删除");
        }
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
     * owner 类资源的数据权限收敛。
     * 20261026-chenweihua：超管与「显式指定 ownerId」都放行 ——
     * 管理员要看全量数据，前端显式传 ownerId 说明它知道自己在看谁。
     */
    private PaymentQuery withOwnerScope(PaymentQuery query) {
        PaymentQuery effective = query == null ? new PaymentQuery() : query;
        if (effective.getOwnerId() == null && !FinanceUserSupport.isSuperAdmin()) {
            Long userId = FinanceUserSupport.currentUserId();
            if (userId != null) {
                effective.setOwnerId(userId);
            }
        }
        return effective;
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
}

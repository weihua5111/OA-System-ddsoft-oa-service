package org.flowengine.crm.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.support.CrmApprovalActorGuard;
import org.flowengine.crm.application.support.CrmApproverResolver;
import org.flowengine.crm.application.support.CrmFinanceSupport;
import org.flowengine.crm.domain.entity.FeCrmExpense;
import org.flowengine.crm.domain.entity.FeCrmInvoice;
import org.flowengine.crm.domain.entity.FeCrmPayment;
import org.flowengine.crm.domain.entity.FeCrmRefund;
import org.flowengine.crm.domain.entity.FeCrmReimbursement;
import org.flowengine.crm.domain.repository.FeCrmApprovalRepository;
import org.flowengine.crm.domain.repository.FeCrmExpenseRepository;
import org.flowengine.crm.domain.repository.FeCrmInvoiceRepository;
import org.flowengine.crm.domain.repository.FeCrmOrderRepository;
import org.flowengine.crm.domain.repository.FeCrmPaymentPlanRepository;
import org.flowengine.crm.domain.repository.FeCrmPaymentRepository;
import org.flowengine.crm.domain.repository.FeCrmRefundRepository;
import org.flowengine.crm.domain.repository.FeCrmReimbursementRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261106-chenweihua（审计 B1，CWE-639）：五张财务单据单条操作的越权收口测试。
 *
 * <p>意图：财务单据的列表接口一直按数据范围收敛，但 {@code detail / update / remove /
 * submit / approve / docDetail} 全走同一个 {@code requireExists → selectById}，
 * 仓储层只按 id + del_flag 过滤 —— 拿到别人的单据 id 就能读能改，
 * 而这些表里是回款金额、税号、银行账号。这里钉的是<b>接线</b>：
 * 守卫确实挂在了这五个服务的唯一入口上，而不只是 {@code CrmScopeGuard} 自己能判定。
 *
 * <p>为什么不用 HTTP 打接口验：全库只有 superadmin 持有 {@code crm:*} 权限，
 * 换普通账号会先在 {@code @SaCheckPermission} 处 403，验不到数据范围这一层；
 * 而带守卫的产物要重启 8083 才生效（端口与并发会话共用，不能擅动）。
 * 所以在应用层直接构造登录态 —— 判定链路与线上一致。
 *
 * <p>报销单单独钉两条：它没有 owner_id，归属位是 applicant_id。
 * 写成 owner_id 的后果不是漏洞被堵住，而是「列表点得进、详情 403」，
 * 因此「自己申请的必须放行」这条同样是列名对齐的证据。
 *
 * <p>放行用例不套 assertDoesNotThrow：一旦守卫误伤，用例会以那条 403 本身失败，
 * 证据相同、少一层重载歧义。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class CrmFinanceWriteScopeGuardTest {

    private static final Long DOC_ID = 5001L;
    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;

    @Mock
    private FeCrmPaymentRepository paymentRepository;
    @Mock
    private FeCrmPaymentPlanRepository paymentPlanRepository;
    @Mock
    private FeCrmInvoiceRepository invoiceRepository;
    @Mock
    private FeCrmExpenseRepository expenseRepository;
    @Mock
    private FeCrmRefundRepository refundRepository;
    @Mock
    private FeCrmReimbursementRepository reimbursementRepository;
    @Mock
    private FeCrmApprovalRepository approvalRepository;
    @Mock
    private FeCrmOrderRepository orderRepository;
    @Mock
    private CrmFinanceSupport financeSupport;
    @Mock
    private CrmApprovalFlowApplicationService approvalFlowApplicationService;
    @Mock
    private CrmDocDetailApplicationService docDetailApplicationService;
    @Mock
    private CrmApproverResolver approverResolver;
    @Mock
    private CrmApprovalActorGuard approvalActorGuard;

    @InjectMocks
    private PaymentApplicationService paymentService;
    @InjectMocks
    private InvoiceApplicationService invoiceService;
    @InjectMocks
    private ExpenseApplicationService expenseService;
    @InjectMocks
    private RefundApplicationService refundService;
    @InjectMocks
    private ReimbursementApplicationService reimbursementService;

    /** 以「某部门的某个人」登录执行一段代码；部门只在归属位不匹配时才会被读到 */
    private static void asUser(Long userId, Long deptId, Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(userId);
            login.when(LoginHelper::getDeptId).thenReturn(deptId);
            action.run();
        }
    }

    /** 以「某个人」登录，不暴露部门（归属位命中时守卫本就不该再查部门） */
    private static void asOwner(Long userId, Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(userId);
            action.run();
        }
    }

    private static ServiceException expectForbidden(Runnable action) {
        ServiceException ex = assertThrows(ServiceException.class, action::run);
        assertEquals(403, ex.getCode(), "越权必须是 403，不能和「不存在」混成同一个码");
        return ex;
    }

    private static FeCrmPayment payment(Long ownerId, Long deptId) {
        FeCrmPayment payment = new FeCrmPayment();
        payment.setId(DOC_ID);
        payment.setOwnerId(ownerId);
        payment.setDeptId(deptId);
        return payment;
    }

    @Test
    void 回款单_读别人的单据_403() {
        when(paymentRepository.selectById(DOC_ID)).thenReturn(payment(OTHER, OTHER_DEPT));
        asUser(ME, MY_DEPT, () -> {
            ServiceException ex = expectForbidden(() -> paymentService.detail(DOC_ID));
            assertEquals("没有权限操作该回款单", ex.getMessage());
        });
    }

    @Test
    void 回款单_删别人的单据_403_且不落库() {
        when(paymentRepository.selectById(DOC_ID)).thenReturn(payment(OTHER, OTHER_DEPT));
        asUser(ME, MY_DEPT, () -> expectForbidden(() -> paymentService.remove(DOC_ID)));
        verify(paymentRepository, never()).deleteById(DOC_ID);
    }

    @Test
    void 回款单_同部门的单据_放行() {
        when(paymentRepository.selectById(DOC_ID)).thenReturn(payment(OTHER, MY_DEPT));
        asUser(ME, MY_DEPT, () -> paymentService.detail(DOC_ID));
    }

    @Test
    void 发票_读别人的单据_403() {
        FeCrmInvoice invoice = new FeCrmInvoice();
        invoice.setId(DOC_ID);
        invoice.setOwnerId(OTHER);
        invoice.setDeptId(OTHER_DEPT);
        when(invoiceRepository.selectById(DOC_ID)).thenReturn(invoice);
        asUser(ME, MY_DEPT, () -> {
            ServiceException ex = expectForbidden(() -> invoiceService.detail(DOC_ID));
            assertEquals("没有权限操作该发票", ex.getMessage());
        });
    }

    @Test
    void 费用_读别人的单据_403() {
        FeCrmExpense expense = new FeCrmExpense();
        expense.setId(DOC_ID);
        expense.setOwnerId(OTHER);
        expense.setDeptId(OTHER_DEPT);
        when(expenseRepository.selectById(DOC_ID)).thenReturn(expense);
        asUser(ME, MY_DEPT, () -> {
            ServiceException ex = expectForbidden(() -> expenseService.detail(DOC_ID));
            assertEquals("没有权限操作该费用", ex.getMessage());
        });
    }

    @Test
    void 退款单_读别人的单据_403() {
        FeCrmRefund refund = new FeCrmRefund();
        refund.setId(DOC_ID);
        refund.setOwnerId(OTHER);
        refund.setDeptId(OTHER_DEPT);
        when(refundRepository.selectById(DOC_ID)).thenReturn(refund);
        asUser(ME, MY_DEPT, () -> {
            ServiceException ex = expectForbidden(() -> refundService.detail(DOC_ID));
            assertEquals("没有权限操作该退款单", ex.getMessage());
        });
    }

    @Test
    void 报销单_归属位是申请人_别人的申请_403() {
        FeCrmReimbursement reimbursement = new FeCrmReimbursement();
        reimbursement.setId(DOC_ID);
        reimbursement.setApplicantId(OTHER);
        reimbursement.setDeptId(OTHER_DEPT);
        when(reimbursementRepository.selectById(DOC_ID)).thenReturn(reimbursement);
        asUser(ME, MY_DEPT, () -> {
            ServiceException ex = expectForbidden(() -> reimbursementService.detail(DOC_ID));
            assertEquals("没有权限操作该报销单", ex.getMessage());
        });
    }

    @Test
    void 报销单_自己申请的_放行_表里没有owner_id() {
        FeCrmReimbursement reimbursement = new FeCrmReimbursement();
        reimbursement.setId(DOC_ID);
        reimbursement.setApplicantId(ME);
        reimbursement.setDeptId(OTHER_DEPT);
        when(reimbursementRepository.selectById(DOC_ID)).thenReturn(reimbursement);
        asOwner(ME, () -> reimbursementService.detail(DOC_ID));
    }

    @Test
    void 超管_读任何人的单据_放行() {
        when(paymentRepository.selectById(DOC_ID)).thenReturn(payment(OTHER, OTHER_DEPT));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            paymentService.detail(DOC_ID);
        }
    }

    @Test
    void 单据不存在_仍报不存在_不被守卫抢话() {
        when(paymentRepository.selectById(DOC_ID)).thenReturn(null);
        asUser(ME, MY_DEPT, () -> {
            ServiceException ex = assertThrows(ServiceException.class, () -> paymentService.detail(DOC_ID));
            assertEquals("回款单不存在或已删除", ex.getMessage());
        });
    }

    @Test
    void 没有登录态_单据操作_403而不是空指针() {
        when(paymentRepository.selectById(DOC_ID)).thenReturn(payment(OTHER, OTHER_DEPT));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenThrow(new IllegalStateException("无 web 上下文"));
            login.when(LoginHelper::getUserId).thenThrow(new IllegalStateException("无 web 上下文"));
            expectForbidden(() -> paymentService.detail(DOC_ID));
        }
    }
}

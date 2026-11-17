package org.flowengine.partner.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mockStatic;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerExitApproveCmd;
import org.flowengine.partner.application.cmd.PartnerExitCancelCmd;
import org.flowengine.partner.application.cmd.PartnerExitCompleteCmd;
import org.flowengine.partner.application.cmd.PartnerExitCreateCmd;
import org.flowengine.partner.application.cmd.PartnerRecoveryCmd;
import org.flowengine.partner.application.cmd.PartnerRecoveryHandleCmd;
import org.flowengine.partner.application.cmd.PartnerSuccessorCmd;
import org.flowengine.partner.application.dto.PartnerExitCheckItem;
import org.flowengine.partner.application.service.impl.FePartnerExitServiceImpl;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerChangeLog;
import org.flowengine.partner.domain.entity.FePartnerExitCase;
import org.flowengine.partner.domain.entity.FePartnerIncentiveAccrual;
import org.flowengine.partner.domain.entity.FePartnerInvoice;
import org.flowengine.partner.domain.entity.FePartnerPaymentPlan;
import org.flowengine.partner.domain.entity.FePartnerPriceProtection;
import org.flowengine.partner.domain.entity.FePartnerPurchaseOrder;
import org.flowengine.partner.domain.entity.FePartnerQbrReview;
import org.flowengine.partner.domain.entity.FePartnerRecoveryItem;
import org.flowengine.partner.domain.entity.FePartnerReviewPlan;
import org.flowengine.partner.domain.entity.FePartnerSensitiveChange;
import org.flowengine.partner.domain.entity.FePartnerSuccessorPlan;
import org.flowengine.partner.domain.query.FePartnerExitCaseQuery;
import org.flowengine.partner.domain.query.FePartnerRecoveryItemQuery;
import org.flowengine.partner.domain.query.FePartnerSuccessorPlanQuery;
import org.flowengine.partner.domain.repository.FePartnerChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerExitCaseRepository;
import org.flowengine.partner.domain.repository.FePartnerIncentiveAccrualRepository;
import org.flowengine.partner.domain.repository.FePartnerInvoiceRepository;
import org.flowengine.partner.domain.repository.FePartnerPaymentPlanRepository;
import org.flowengine.partner.domain.repository.FePartnerPriceProtectionRepository;
import org.flowengine.partner.domain.repository.FePartnerPurchaseOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerQbrReviewRepository;
import org.flowengine.partner.domain.repository.FePartnerRecoveryItemRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerReviewPlanRepository;
import org.flowengine.partner.domain.repository.FePartnerSensitiveChangeRepository;
import org.flowengine.partner.domain.repository.FePartnerSuccessorPlanRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 退出流程族应用服务契约口径测试（契约 05 卷 §5.8 / 附录 A.100.17，真源 demo/exit.ts + governance.ts exitChecklist）。
 * 20261116-chenweihua：钉住案件状态机（draft→checklist→approved→executing→completed，三态可 cancelled）、
 * 查重门禁、审批人≠发起人 + 清单阻塞门禁、承接方 qualified 且≠退出方 + 份额合计≤1、回收全结清 + 承接全覆盖才可完成、
 * 完成退出落地 retainStatusMap（archive→exited/blacklist→blacklisted/reactivate→frozen，角色级联 + 变更流水）、
 * 前置清单 7 项 partner 级跨域聚合口径、各校验外壳文案、缺省值与 trim、乐观锁冲突、读面分页归一与过滤。
 *
 * <p>三资源 CRUD 用手写 fake（乐观锁/分页可控）；partner/changelog + 8 清单源端口用 Mockito mock
 * （FePartnerInfoServiceImplTest 先例），仅 stub 各路径实际调用方法，避免 STRICT_STUBS 未用桩。</p>
 *
 * @author chenweihua
 * @date 2026-11-16
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerExitServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String ROLES_ACTIVE = "[{\"type\":\"distributor\",\"grade\":\"A\",\"status\":\"active\"}]";

    private final FakeExitCaseRepository exitCaseRepo = new FakeExitCaseRepository();
    private final FakeSuccessorPlanRepository successorRepo = new FakeSuccessorPlanRepository();
    private final FakeRecoveryItemRepository recoveryRepo = new FakeRecoveryItemRepository();
    private final FePartnerRepository partnerRepo = mock(FePartnerRepository.class);
    private final FePartnerChangeLogRepository changeLogRepo = mock(FePartnerChangeLogRepository.class);
    private final FePartnerPurchaseOrderRepository purchaseOrderRepo = mock(FePartnerPurchaseOrderRepository.class);
    private final FePartnerInvoiceRepository invoiceRepo = mock(FePartnerInvoiceRepository.class);
    private final FePartnerPaymentPlanRepository paymentPlanRepo = mock(FePartnerPaymentPlanRepository.class);
    private final FePartnerIncentiveAccrualRepository incentiveAccrualRepo = mock(FePartnerIncentiveAccrualRepository.class);
    private final FePartnerPriceProtectionRepository priceProtectionRepo = mock(FePartnerPriceProtectionRepository.class);
    private final FePartnerSensitiveChangeRepository sensitiveChangeRepo = mock(FePartnerSensitiveChangeRepository.class);
    private final FePartnerReviewPlanRepository reviewPlanRepo = mock(FePartnerReviewPlanRepository.class);
    private final FePartnerQbrReviewRepository qbrReviewRepo = mock(FePartnerQbrReviewRepository.class);

    private final FePartnerExitServiceImpl service = new FePartnerExitServiceImpl(
            exitCaseRepo, successorRepo, recoveryRepo, partnerRepo, changeLogRepo,
            purchaseOrderRepo, invoiceRepo, paymentPlanRepo, incentiveAccrualRepo,
            priceProtectionRepo, sensitiveChangeRepo, reviewPlanRepo, qbrReviewRepo);

    // ==================== ① 退出案件 ====================

    @Test
    void 创建案件_校验外壳() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("退出发起信息不能为空",
                    assertThrows(ServiceException.class, () -> service.createCase(null)).getMessage());
            assertEquals("退出发起被拦截：请选择伙伴；请选择退出类型；请填写退出原因；请填写发起人；请选择关系保留策略",
                    assertThrows(ServiceException.class,
                            () -> service.createCase(exitCmd(null, "bad", " ", " ", "bad"))).getMessage());
        }
    }

    @Test
    void 创建案件_缺省值与trim() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.createCase(exitCmd(1L, "voluntary", " 战略调整 ", " 张三 ", "archive"));
            FePartnerExitCase c = exitCaseRepo.selectById(id);
            assertEquals("draft", c.getStatus());
            assertEquals("voluntary", c.getType());
            assertEquals("战略调整", c.getReason(), "reason trim");
            assertEquals("张三", c.getInitiator(), "initiator trim");
            assertEquals("archive", c.getRetainStrategy());
            assertEquals(1L, c.getPartnerId());
            assertEquals(daysFromNow(0), c.getInitiatedAt());
            assertTrue(c.getExitNo().startsWith("EX-" + LocalDate.now().getYear() + "-"), "编号前缀+年份+完整雪花");
            assertNull(c.getApprover());
            assertNull(c.getApprovedAt());
            assertEquals(1, c.getVersion());
        }
    }

    @Test
    void 创建案件_查重门禁() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            seedCase(1L, "executing", "archive");
            assertEquals("退出发起被拦截：该伙伴已有进行中的退出案件（EX-SEED），不可重复发起",
                    assertThrows(ServiceException.class,
                            () -> service.createCase(exitCmd(1L, "voluntary", "原因", "张三", "archive"))).getMessage());
            seedCase(2L, "completed", "archive");
            Long id = service.createCase(exitCmd(2L, "involuntary", "原因", "张三", "blacklist"));
            assertEquals("draft", exitCaseRepo.selectById(id).getStatus(), "已完成案件不挡新发起");
        }
    }

    @Test
    void 提交核查_守卫与状态() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("退出案件不存在",
                    assertThrows(ServiceException.class, () -> service.submitCase(999999L)).getMessage());
            Long checklist = seedCase(1L, "checklist", "archive");
            assertEquals("只有草稿状态的案件可以提交核查",
                    assertThrows(ServiceException.class, () -> service.submitCase(checklist)).getMessage());
        }
    }

    @Test
    void 提交核查_全部通过文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long draft = seedCase(1L, "draft", "archive");
            stubClearChecklist();
            assertEquals("案件 EX-SEED 已进入清单核查：前置清单全部通过，可提交审批", service.submitCase(draft));
            assertEquals("checklist", exitCaseRepo.selectById(draft).getStatus());
        }
    }

    @Test
    void 提交核查_阻塞文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long draft = seedCase(1L, "draft", "archive");
            stubChecklistPages(List.of(transitOrder("PO-1", "10")), List.of(), List.of(), List.of());
            assertEquals("案件 EX-SEED 已进入清单核查：1 项阻塞未清零，暂不可批准", service.submitCase(draft));
        }
    }

    @Test
    void 提交核查_乐观锁冲突() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long draft = seedCase(1L, "draft", "archive");
            exitCaseRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.submitCase(draft)).getMessage());
        }
    }

    @Test
    void 审批_守卫序与意见必填() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long draft = seedCase(1L, "draft", "archive");
            assertEquals("只有清单核查中的案件可以审批",
                    assertThrows(ServiceException.class,
                            () -> service.approveCase(draft, approveCmd("李四", "同意"))).getMessage());
            Long checklist = seedCase(1L, "checklist", "archive");
            assertEquals("审批信息不能为空",
                    assertThrows(ServiceException.class, () -> service.approveCase(checklist, null)).getMessage());
            stubClearChecklist();
            assertEquals("退出审批被拦截：请填写审批人；请填写审批意见",
                    assertThrows(ServiceException.class,
                            () -> service.approveCase(checklist, approveCmd(" ", " "))).getMessage());
        }
    }

    @Test
    void 审批_不相容职务分离() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long checklist = seedCase(1L, "checklist", "archive");
            stubClearChecklist();
            assertEquals("退出审批被拦截：审批人不能与发起人相同（不相容职务分离）",
                    assertThrows(ServiceException.class,
                            () -> service.approveCase(checklist, approveCmd("张三", "同意"))).getMessage());
        }
    }

    @Test
    void 审批_清单阻塞禁止批准() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long checklist = seedCase(1L, "checklist", "archive");
            stubChecklistPages(List.of(transitOrder("PO-1", "10")), List.of(), List.of(), List.of());
            assertEquals("退出审批被拦截：前置清单未清零：在途采购订单（阻塞项未清零禁止退出）",
                    assertThrows(ServiceException.class,
                            () -> service.approveCase(checklist, approveCmd("李四", "同意"))).getMessage());
        }
    }

    @Test
    void 审批_通过缺省值与trim() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long checklist = seedCase(1L, "checklist", "archive");
            stubClearChecklist();
            service.approveCase(checklist, approveCmd(" 李四 ", " 同意退出 "));
            FePartnerExitCase c = exitCaseRepo.selectById(checklist);
            assertEquals("approved", c.getStatus());
            assertEquals("李四", c.getApprover(), "approver trim");
            assertEquals("同意退出", c.getOpinion(), "opinion trim");
            assertEquals(daysFromNow(0), c.getApprovedAt());
        }
    }

    @Test
    void 审批_乐观锁冲突() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long checklist = seedCase(1L, "checklist", "archive");
            stubClearChecklist();
            exitCaseRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.approveCase(checklist, approveCmd("李四", "同意"))).getMessage());
        }
    }

    @Test
    void 取消_守卫与缺省值() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(1L, "executing", "archive");
            assertEquals("只有草稿 / 清单核查 / 已批准阶段的案件可以取消",
                    assertThrows(ServiceException.class,
                            () -> service.cancelCase(executing, cancelCmd("张三", "原因"))).getMessage());
            Long draft = seedCase(1L, "draft", "archive");
            assertEquals("取消信息不能为空",
                    assertThrows(ServiceException.class, () -> service.cancelCase(draft, null)).getMessage());
            assertEquals("取消被拦截：请填写操作人；请填写取消原因",
                    assertThrows(ServiceException.class,
                            () -> service.cancelCase(draft, cancelCmd(" ", " "))).getMessage());
            service.cancelCase(draft, cancelCmd(" 张三 ", " 伙伴冻结 "));
            FePartnerExitCase c = exitCaseRepo.selectById(draft);
            assertEquals("cancelled", c.getStatus());
            assertEquals("张三", c.getCancelOperator(), "cancelOperator trim");
            assertEquals("伙伴冻结", c.getCancelReason(), "cancelReason trim");
            assertEquals(daysFromNow(0), c.getCancelledAt());
        }
    }

    @Test
    void 启动_仅已批准() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("退出案件不存在",
                    assertThrows(ServiceException.class, () -> service.startCase(999999L)).getMessage());
            Long draft = seedCase(1L, "draft", "archive");
            assertEquals("只有已批准的案件可以启动执行",
                    assertThrows(ServiceException.class, () -> service.startCase(draft)).getMessage());
            Long approved = seedCase(1L, "approved", "archive");
            service.startCase(approved);
            FePartnerExitCase c = exitCaseRepo.selectById(approved);
            assertEquals("executing", c.getStatus());
            assertEquals(daysFromNow(0), c.getStartedAt());
        }
    }

    @Test
    void 完成_守卫与校验外壳() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long approved = seedCase(1L, "approved", "archive");
            assertEquals("只有执行中的案件可以完成退出",
                    assertThrows(ServiceException.class,
                            () -> service.completeCase(approved, completeCmd("张三", "说明"))).getMessage());
            Long executing = seedCase(1L, "executing", "archive");
            assertEquals("完成信息不能为空",
                    assertThrows(ServiceException.class, () -> service.completeCase(executing, null)).getMessage());
            assertEquals("完成退出被拦截：请填写经办人；请填写退出完成说明",
                    assertThrows(ServiceException.class,
                            () -> service.completeCase(executing, completeCmd(" ", " "))).getMessage());
        }
    }

    @Test
    void 完成_回收未结清门禁() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(1L, "executing", "archive");
            seedRecovery(executing, 1L, "pending", "模具A");
            assertEquals("完成退出被拦截：存在 1 项未结清回收项（模具A），须全部回收或核销",
                    assertThrows(ServiceException.class,
                            () -> service.completeCase(executing, completeCmd("张三", "说明"))).getMessage());
        }
    }

    @Test
    void 完成_承接未确认门禁() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(1L, "executing", "archive");
            seedSuccessor(executing, 1L, 2L, "proposed", new BigDecimal("1"));
            assertEquals("完成退出被拦截：存在 1 条承接方案未确认",
                    assertThrows(ServiceException.class,
                            () -> service.completeCase(executing, completeCmd("张三", "说明"))).getMessage());
        }
    }

    @Test
    void 完成_承接未全覆盖门禁() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(1L, "executing", "archive");
            seedSuccessor(executing, 1L, 2L, "confirmed", new BigDecimal("0.5"));
            assertEquals("完成退出被拦截：承接比例合计 50%，须全覆盖（合计 100%）",
                    assertThrows(ServiceException.class,
                            () -> service.completeCase(executing, completeCmd("张三", "说明"))).getMessage());
        }
    }

    @Test
    void 完成_零方案archive落地exited() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(1L, "executing", "archive");
            FePartner partner = partner(1L, "qualified", "甲", ROLES_ACTIVE);
            when(partnerRepo.selectById(1L)).thenReturn(partner);
            when(partnerRepo.update(any())).thenReturn(1);
            service.completeCase(executing, completeCmd(" 张三 ", " 退出完成 "));
            FePartnerExitCase c = exitCaseRepo.selectById(executing);
            assertEquals("completed", c.getStatus());
            assertEquals("退出完成", c.getCompleteNote(), "completeNote trim");
            assertEquals(daysFromNow(0), c.getCompletedAt());
            assertEquals("exited", partner.getStatus(), "archive→exited");
            assertTrue(partner.getRoles().contains("active"), "exited 角色不动");
            ArgumentCaptor<FePartnerChangeLog> captor = ArgumentCaptor.forClass(FePartnerChangeLog.class);
            verify(changeLogRepo).insert(captor.capture());
            assertEquals("exited（退出案件 EX-SEED 完成：归档退出）", captor.getValue().getNewValue());
            assertEquals("状态", captor.getValue().getChangeType());
            assertEquals("生命周期", captor.getValue().getFieldName());
            assertNull(captor.getValue().getReasonCode(), "系统副作用 reasonCode 传 null");
        }
    }

    @Test
    void 完成_blacklist角色全suspended() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(1L, "executing", "blacklist");
            FePartner partner = partner(1L, "qualified", "甲",
                    "[{\"type\":\"distributor\",\"grade\":\"A\",\"status\":\"active\"},{\"type\":\"service\",\"grade\":\"B\",\"status\":\"active\"}]");
            when(partnerRepo.selectById(1L)).thenReturn(partner);
            when(partnerRepo.update(any())).thenReturn(1);
            service.completeCase(executing, completeCmd("张三", "说明"));
            assertEquals("blacklisted", partner.getStatus(), "blacklist→blacklisted");
            assertFalse(partner.getRoles().contains("\"active\""), "角色全 suspended");
            assertTrue(partner.getRoles().contains("suspended"));
            ArgumentCaptor<FePartnerChangeLog> captor = ArgumentCaptor.forClass(FePartnerChangeLog.class);
            verify(changeLogRepo).insert(captor.capture());
            assertTrue(captor.getValue().getNewValue().startsWith("blacklisted（退出案件 EX-SEED 完成：列入黑名单）"));
        }
    }

    @Test
    void 完成_reactivate冻结() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(1L, "executing", "reactivate");
            FePartner partner = partner(1L, "qualified", "甲", ROLES_ACTIVE);
            when(partnerRepo.selectById(1L)).thenReturn(partner);
            when(partnerRepo.update(any())).thenReturn(1);
            service.completeCase(executing, completeCmd("张三", "说明"));
            assertEquals("frozen", partner.getStatus(), "reactivate→frozen");
            assertTrue(partner.getRoles().contains("suspended"), "frozen 角色全 suspended");
        }
    }

    @Test
    void 完成_伙伴不存在不阻断() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(999L, "executing", "archive");
            service.completeCase(executing, completeCmd("张三", "说明"));
            assertEquals("completed", exitCaseRepo.selectById(executing).getStatus());
            verify(changeLogRepo, never()).insert(any());
        }
    }

    @Test
    void 完成_全结清全覆盖成功() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(1L, "executing", "archive");
            seedRecovery(executing, 1L, "recovered", "模具A");
            seedRecovery(executing, 1L, "written_off", "损耗B");
            seedSuccessor(executing, 1L, 2L, "confirmed", new BigDecimal("0.6"));
            seedSuccessor(executing, 1L, 3L, "active", new BigDecimal("0.4"));
            FePartner partner = partner(1L, "qualified", "甲", ROLES_ACTIVE);
            when(partnerRepo.selectById(1L)).thenReturn(partner);
            when(partnerRepo.update(any())).thenReturn(1);
            service.completeCase(executing, completeCmd("张三", "说明"));
            assertEquals("completed", exitCaseRepo.selectById(executing).getStatus());
            assertEquals("exited", partner.getStatus());
        }
    }

    @Test
    void 完成_乐观锁冲突() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(1L, "executing", "archive");
            exitCaseRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.completeCase(executing, completeCmd("张三", "说明"))).getMessage());
        }
    }

    // ==================== ② 承接方案 ====================

    @Test
    void 新增承接_校验外壳() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("承接方案信息不能为空",
                    assertThrows(ServiceException.class, () -> service.createSuccessor(null)).getMessage());
            Long approved = seedCase(1L, "approved", "archive");
            assertEquals("承接方案被拦截：请选择承接方伙伴；请选择承接分类；承接比例须在 0–100% 之间；请填写承接说明",
                    assertThrows(ServiceException.class,
                            () -> service.createSuccessor(successorCmd(approved, null, "bad", null, " "))).getMessage());
        }
    }

    @Test
    void 新增承接_案件状态守卫() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("只有已批准 / 执行中的案件可以制定承接方案",
                    assertThrows(ServiceException.class,
                            () -> service.createSuccessor(successorCmd(999999L, 2L, "region", new BigDecimal("0.5"), "说明"))).getMessage());
            Long draft = seedCase(1L, "draft", "archive");
            assertEquals("只有已批准 / 执行中的案件可以制定承接方案",
                    assertThrows(ServiceException.class,
                            () -> service.createSuccessor(successorCmd(draft, 2L, "region", new BigDecimal("0.5"), "说明"))).getMessage());
        }
    }

    @Test
    void 新增承接_承接方校验() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long approved = seedCase(1L, "approved", "archive");
            assertEquals("承接方案被拦截：承接方伙伴不存在",
                    assertThrows(ServiceException.class,
                            () -> service.createSuccessor(successorCmd(approved, 999L, "region", new BigDecimal("0.5"), "说明"))).getMessage());
            when(partnerRepo.selectById(1L)).thenReturn(partner(1L, "qualified", "甲", ROLES_ACTIVE));
            assertEquals("承接方案被拦截：承接方不能是退出方自身",
                    assertThrows(ServiceException.class,
                            () -> service.createSuccessor(successorCmd(approved, 1L, "region", new BigDecimal("0.5"), "说明"))).getMessage());
            when(partnerRepo.selectById(2L)).thenReturn(partner(2L, "frozen", "乙", ROLES_ACTIVE));
            assertEquals("承接方案被拦截：承接方「乙」非合格状态（frozen），不可承接",
                    assertThrows(ServiceException.class,
                            () -> service.createSuccessor(successorCmd(approved, 2L, "region", new BigDecimal("0.5"), "说明"))).getMessage());
        }
    }

    @Test
    void 新增承接_份额合计上限() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long approved = seedCase(1L, "approved", "archive");
            seedSuccessor(approved, 1L, 3L, "proposed", new BigDecimal("0.7"));
            when(partnerRepo.selectById(2L)).thenReturn(partner(2L, "qualified", "乙", ROLES_ACTIVE));
            assertEquals("承接方案被拦截：承接比例合计将达 120%，超过 100%（当前已占 70%）",
                    assertThrows(ServiceException.class,
                            () -> service.createSuccessor(successorCmd(approved, 2L, "region", new BigDecimal("0.5"), "说明"))).getMessage());
        }
    }

    @Test
    void 新增承接_缺省值与trim() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long approved = seedCase(1L, "approved", "archive");
            when(partnerRepo.selectById(2L)).thenReturn(partner(2L, "qualified", "乙", ROLES_ACTIVE));
            Long id = service.createSuccessor(successorCmd(approved, 2L, "region", new BigDecimal("0.5"), " 承接说明 "));
            FePartnerSuccessorPlan s = successorRepo.selectById(id);
            assertEquals("proposed", s.getStatus());
            assertEquals(approved, s.getExitId());
            assertEquals(1L, s.getPartnerId(), "partnerId 借父案件派生");
            assertEquals(2L, s.getSuccessorId());
            assertEquals("region", s.getCategory());
            assertEquals(0, new BigDecimal("0.5").compareTo(s.getShare()));
            assertEquals("承接说明", s.getNote(), "note trim");
            assertEquals(daysFromNow(0), s.getCreatedAt());
            assertNull(s.getConfirmedAt());
            assertEquals(1, s.getVersion());
        }
    }

    @Test
    void 确认_仅待确认且案件批准执行() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long approved = seedCase(1L, "approved", "archive");
            Long proposed = seedSuccessor(approved, 1L, 2L, "proposed", new BigDecimal("0.5"));
            service.confirmSuccessor(proposed);
            FePartnerSuccessorPlan s = successorRepo.selectById(proposed);
            assertEquals("confirmed", s.getStatus());
            assertEquals(daysFromNow(0), s.getConfirmedAt());
            assertEquals("只有待确认的承接方案可以确认",
                    assertThrows(ServiceException.class, () -> service.confirmSuccessor(proposed)).getMessage());
            Long draft = seedCase(1L, "draft", "archive");
            Long underDraft = seedSuccessor(draft, 1L, 2L, "proposed", new BigDecimal("0.5"));
            assertEquals("只有待确认的承接方案可以确认",
                    assertThrows(ServiceException.class, () -> service.confirmSuccessor(underDraft)).getMessage());
        }
    }

    @Test
    void 生效_仅执行中已确认() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(1L, "executing", "archive");
            Long confirmed = seedSuccessor(executing, 1L, 2L, "confirmed", new BigDecimal("1"));
            service.activateSuccessor(confirmed);
            assertEquals("active", successorRepo.selectById(confirmed).getStatus());
            Long approved = seedCase(1L, "approved", "archive");
            Long underApproved = seedSuccessor(approved, 1L, 2L, "confirmed", new BigDecimal("1"));
            assertEquals("只有执行中案件的已确认方案可以生效",
                    assertThrows(ServiceException.class, () -> service.activateSuccessor(underApproved)).getMessage());
            Long proposed = seedSuccessor(executing, 1L, 3L, "proposed", new BigDecimal("0.5"));
            assertEquals("只有执行中案件的已确认方案可以生效",
                    assertThrows(ServiceException.class, () -> service.activateSuccessor(proposed)).getMessage());
        }
    }

    @Test
    void 移除_仅待确认与乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(1L, "executing", "archive");
            Long confirmed = seedSuccessor(executing, 1L, 2L, "confirmed", new BigDecimal("1"));
            assertEquals("只有待确认的承接方案可以移除",
                    assertThrows(ServiceException.class, () -> service.removeSuccessor(confirmed)).getMessage());
            Long proposed = seedSuccessor(executing, 1L, 3L, "proposed", new BigDecimal("0.5"));
            service.removeSuccessor(proposed);
            assertNull(successorRepo.selectById(proposed), "逻辑删后查不到");
            Long another = seedSuccessor(executing, 1L, 4L, "proposed", new BigDecimal("0.5"));
            successorRepo.failNextDelete = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.removeSuccessor(another)).getMessage());
        }
    }

    // ==================== ③ 资产回收 ====================

    @Test
    void 登记回收_校验外壳与案件守卫() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("回收项信息不能为空",
                    assertThrows(ServiceException.class, () -> service.createRecovery(null)).getMessage());
            assertEquals("只有已批准 / 执行中的案件可以登记回收项",
                    assertThrows(ServiceException.class,
                            () -> service.createRecovery(recoveryCmd(999999L, "inventory", "模具", 1, BigDecimal.ONE, null))).getMessage());
            Long approved = seedCase(1L, "approved", "archive");
            assertEquals("回收登记被拦截：请选择回收类型；请填写回收项名称；数量须为正整数；金额不能为负",
                    assertThrows(ServiceException.class,
                            () -> service.createRecovery(recoveryCmd(approved, "bad", " ", null, null, null))).getMessage());
        }
    }

    @Test
    void 登记回收_缺省值与trim() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long approved = seedCase(1L, "approved", "archive");
            Long id = service.createRecovery(recoveryCmd(approved, "inventory", " 模具 ", 2, new BigDecimal("3.5"), " 备注 "));
            FePartnerRecoveryItem r = recoveryRepo.selectById(id);
            assertEquals("pending", r.getStatus());
            assertEquals(approved, r.getExitId());
            assertEquals(1L, r.getPartnerId(), "partnerId 借父案件派生");
            assertEquals("inventory", r.getType());
            assertEquals("模具", r.getName(), "name trim");
            assertEquals(2, r.getQuantity());
            assertEquals(0, new BigDecimal("3.5").compareTo(r.getAmount()));
            assertEquals("备注", r.getNote(), "note trim");
            assertNull(r.getSettledAt());
            assertEquals(1, r.getVersion());
            Long noNote = service.createRecovery(recoveryCmd(approved, "asset", "设备", 1, BigDecimal.ZERO, " "));
            assertNull(recoveryRepo.selectById(noNote).getNote(), "空白 note 落 null");
        }
    }

    @Test
    void 启动回收_仅待回收与负责人必填() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(1L, "executing", "archive");
            Long processing = seedRecovery(executing, 1L, "processing", "模具A");
            assertEquals("只有待回收的回收项可以启动回收",
                    assertThrows(ServiceException.class,
                            () -> service.handleRecovery(processing, handleCmd("张三", null))).getMessage());
            Long pending = seedRecovery(executing, 1L, "pending", "模具B");
            assertEquals("启动回收被拦截：请填写回收负责人",
                    assertThrows(ServiceException.class, () -> service.handleRecovery(pending, null)).getMessage());
            assertEquals("启动回收被拦截：请填写回收负责人",
                    assertThrows(ServiceException.class,
                            () -> service.handleRecovery(pending, handleCmd(" ", null))).getMessage());
            service.handleRecovery(pending, handleCmd(" 张三 ", " 启动说明 "));
            FePartnerRecoveryItem r = recoveryRepo.selectById(pending);
            assertEquals("processing", r.getStatus());
            assertEquals("张三", r.getHandler(), "handler trim");
            assertEquals("启动说明", r.getNote(), "note trim");
        }
    }

    @Test
    void 确认回收_仅回收中与校验外壳() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(1L, "executing", "archive");
            Long pending = seedRecovery(executing, 1L, "pending", "模具A");
            assertEquals("只有回收中的回收项可以确认回收",
                    assertThrows(ServiceException.class,
                            () -> service.recoverItem(pending, handleCmd("张三", "说明"))).getMessage());
            Long processing = seedRecovery(executing, 1L, "processing", "模具B");
            assertEquals("回收确认信息不能为空",
                    assertThrows(ServiceException.class, () -> service.recoverItem(processing, null)).getMessage());
            assertEquals("回收确认被拦截：请填写回收负责人；请填写回收说明（凭证 / 去向）",
                    assertThrows(ServiceException.class,
                            () -> service.recoverItem(processing, handleCmd(" ", " "))).getMessage());
            service.recoverItem(processing, handleCmd(" 张三 ", " 已入库 "));
            FePartnerRecoveryItem r = recoveryRepo.selectById(processing);
            assertEquals("recovered", r.getStatus());
            assertEquals("张三", r.getHandler());
            assertEquals("已入库", r.getNote());
            assertEquals(daysFromNow(0), r.getSettledAt());
        }
    }

    @Test
    void 核销_守卫与校验外壳() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(1L, "executing", "archive");
            Long recovered = seedRecovery(executing, 1L, "recovered", "模具A");
            assertEquals("只有待回收 / 回收中的回收项可以核销",
                    assertThrows(ServiceException.class,
                            () -> service.writeOffItem(recovered, handleCmd("张三", "原因"))).getMessage());
            Long pending = seedRecovery(executing, 1L, "pending", "模具B");
            assertEquals("核销信息不能为空",
                    assertThrows(ServiceException.class, () -> service.writeOffItem(pending, null)).getMessage());
            assertEquals("核销被拦截：请填写核销经办人；请填写核销原因（损耗 / 折价 / 灭失依据）",
                    assertThrows(ServiceException.class,
                            () -> service.writeOffItem(pending, handleCmd(" ", " "))).getMessage());
            service.writeOffItem(pending, handleCmd(" 张三 ", " 损耗灭失 "));
            FePartnerRecoveryItem r = recoveryRepo.selectById(pending);
            assertEquals("written_off", r.getStatus());
            assertEquals("张三", r.getHandler());
            assertEquals("损耗灭失", r.getNote());
            assertEquals(daysFromNow(0), r.getSettledAt());
            Long processing = seedRecovery(executing, 1L, "processing", "模具C");
            service.writeOffItem(processing, handleCmd("张三", "折价"));
            assertEquals("written_off", recoveryRepo.selectById(processing).getStatus(), "回收中可核销");
        }
    }

    @Test
    void 回收动作_乐观锁冲突() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long executing = seedCase(1L, "executing", "archive");
            Long pending = seedRecovery(executing, 1L, "pending", "模具A");
            recoveryRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.handleRecovery(pending, handleCmd("张三", null))).getMessage());
        }
    }

    // ==================== ④ 前置清单与读面 ====================

    @Test
    void 清单_7项全清() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long draft = seedCase(1L, "draft", "archive");
            stubClearChecklist();
            List<PartnerExitCheckItem> items = service.checklist(draft);
            assertEquals(7, items.size());
            assertEquals(List.of("order", "invoice", "incentive", "sensitive", "review", "kyb", "qbr"),
                    items.stream().map(PartnerExitCheckItem::getCode).collect(Collectors.toList()));
            assertTrue(items.stream().noneMatch(i -> Boolean.TRUE.equals(i.getBlocked())), "全清无阻塞");
            PartnerExitCheckItem kyb = items.stream().filter(i -> "kyb".equals(i.getCode())).findFirst().orElseThrow();
            assertEquals("核验无异常", kyb.getDetail(), "KYB P3 暂缓计 0");
            PartnerExitCheckItem order = items.stream().filter(i -> "order".equals(i.getCode())).findFirst().orElseThrow();
            assertEquals("无在途未交付订单", order.getDetail());
        }
    }

    @Test
    void 清单_各项阻塞口径() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long draft = seedCase(1L, "draft", "archive");
            stubChecklistPages(List.of(transitOrder("PO-1", "10")),
                    List.of(invoice("matched")), List.of(payment("approved", "5")),
                    List.of(protection("approved", "1")));
            when(incentiveAccrualRepo.selectByPartnerId(any())).thenReturn(List.of(accrual("accrued", "2")));
            when(sensitiveChangeRepo.selectByPartnerIds(any())).thenReturn(List.of(sensitive("pending")));
            when(reviewPlanRepo.selectByPartnerId(any())).thenReturn(List.of(review("overdue")));
            when(qbrReviewRepo.selectByPartnerId(any())).thenReturn(List.of(qbr("[{\"status\":\"open\"}]")));
            List<PartnerExitCheckItem> items = service.checklist(draft);
            Map<String, PartnerExitCheckItem> byCode = items.stream()
                    .collect(Collectors.toMap(PartnerExitCheckItem::getCode, i -> i));
            assertTrue(byCode.get("order").getBlocked());
            assertEquals("1 笔在途未交付订单，合计 10.00 万（PO-1）", byCode.get("order").getDetail());
            assertTrue(byCode.get("invoice").getBlocked());
            assertEquals("未结发票 1 笔、未付付款计划 1 笔，合计 5.00 万", byCode.get("invoice").getDetail());
            assertTrue(byCode.get("incentive").getBlocked());
            assertEquals("未兑付激励 2.00 万（含价格保护 1.00 万），共 2 笔待结清", byCode.get("incentive").getDetail());
            assertTrue(byCode.get("sensitive").getBlocked());
            assertEquals("存在 1 条待复核的账户/税号变更", byCode.get("sensitive").getDetail());
            assertTrue(byCode.get("review").getBlocked());
            assertEquals("存在 1 项逾期复审", byCode.get("review").getDetail());
            assertFalse(byCode.get("kyb").getBlocked());
            assertTrue(byCode.get("qbr").getBlocked());
            assertEquals("存在 1 项未闭环改进项", byCode.get("qbr").getDetail());
        }
    }

    @Test
    void 清单_incentive按金额而非笔数() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long draft = seedCase(1L, "draft", "archive");
            stubClearChecklist();
            when(incentiveAccrualRepo.selectByPartnerId(any())).thenReturn(List.of(accrual("accrued", "0")));
            List<PartnerExitCheckItem> items = service.checklist(draft);
            PartnerExitCheckItem incentive = items.stream().filter(i -> "incentive".equals(i.getCode())).findFirst().orElseThrow();
            assertFalse(incentive.getBlocked(), "计提笔数存在但金额为 0 不阻塞");
            assertEquals("激励台账无未兑现余额", incentive.getDetail());
        }
    }

    @Test
    void 列表_分页归一与过滤() {
        seedCase(1L, "draft", "archive");
        seedCase(1L, "completed", "archive");
        seedCase(2L, "draft", "archive");
        Long c1 = exitCaseRepo.selectPage(1, 10, new FePartnerExitCaseQuery().setPartnerId(1L)).getRows().get(0).getId();
        seedSuccessor(c1, 1L, 2L, "proposed", new BigDecimal("0.5"));
        seedRecovery(c1, 1L, "pending", "模具A");

        assertEquals(2L, service.pageCase(1, 10, new FePartnerExitCaseQuery().setPartnerId(1L)).getTotal());
        service.pageCase(0, 0, null);
        assertEquals(1, exitCaseRepo.lastPageNum, "pageNum≤0 归一 1");
        assertEquals(10, exitCaseRepo.lastPageSize, "pageSize≤0 缺省 10");
        service.pageCase(2, 9999, null);
        assertEquals(500, exitCaseRepo.lastPageSize, "pageSize 上限 500");
        assertEquals(3L, service.pageCase(1, 10, null).getTotal(), "partnerId 空不裁剪");

        assertEquals(1L, service.pageSuccessor(1, 10, new FePartnerSuccessorPlanQuery().setExitId(c1)).getTotal());
        service.pageSuccessor(0, 0, null);
        assertEquals(1, successorRepo.lastPageNum);
        assertEquals(10, successorRepo.lastPageSize);

        assertEquals(1L, service.pageRecovery(1, 10, new FePartnerRecoveryItemQuery().setStatus("pending")).getTotal());
        service.pageRecovery(0, 0, null);
        assertEquals(1, recoveryRepo.lastPageNum);
        assertEquals(10, recoveryRepo.lastPageSize);
    }

    // ==================== 测试辅助 ====================

    private static MockedStatic<LoginHelper> loginAs() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }

    private void stubClearChecklist() {
        stubChecklistPages(List.of(), List.of(), List.of(), List.of());
    }

    private void stubChecklistPages(List<FePartnerPurchaseOrder> po, List<FePartnerInvoice> inv,
                                    List<FePartnerPaymentPlan> pay, List<FePartnerPriceProtection> prot) {
        when(purchaseOrderRepo.page(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(PageResult.of(new ArrayList<>(po), po.size(), 1, 500));
        when(invoiceRepo.page(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(PageResult.of(new ArrayList<>(inv), inv.size(), 1, 500));
        when(paymentPlanRepo.page(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(PageResult.of(new ArrayList<>(pay), pay.size(), 1, 500));
        when(priceProtectionRepo.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(new ArrayList<>(prot), prot.size(), 1, 500));
    }

    private static PartnerExitCreateCmd exitCmd(Long partnerId, String type, String reason, String initiator, String retainStrategy) {
        PartnerExitCreateCmd cmd = new PartnerExitCreateCmd();
        cmd.setPartnerId(partnerId);
        cmd.setType(type);
        cmd.setReason(reason);
        cmd.setInitiator(initiator);
        cmd.setRetainStrategy(retainStrategy);
        return cmd;
    }

    private static PartnerExitApproveCmd approveCmd(String approver, String opinion) {
        PartnerExitApproveCmd cmd = new PartnerExitApproveCmd();
        cmd.setApprover(approver);
        cmd.setOpinion(opinion);
        return cmd;
    }

    private static PartnerExitCancelCmd cancelCmd(String operator, String reason) {
        PartnerExitCancelCmd cmd = new PartnerExitCancelCmd();
        cmd.setOperator(operator);
        cmd.setReason(reason);
        return cmd;
    }

    private static PartnerExitCompleteCmd completeCmd(String operator, String note) {
        PartnerExitCompleteCmd cmd = new PartnerExitCompleteCmd();
        cmd.setOperator(operator);
        cmd.setNote(note);
        return cmd;
    }

    private static PartnerSuccessorCmd successorCmd(Long exitId, Long successorId, String category, BigDecimal share, String note) {
        PartnerSuccessorCmd cmd = new PartnerSuccessorCmd();
        cmd.setExitId(exitId);
        cmd.setSuccessorId(successorId);
        cmd.setCategory(category);
        cmd.setShare(share);
        cmd.setNote(note);
        return cmd;
    }

    private static PartnerRecoveryCmd recoveryCmd(Long exitId, String type, String name, Integer quantity, BigDecimal amount, String note) {
        PartnerRecoveryCmd cmd = new PartnerRecoveryCmd();
        cmd.setExitId(exitId);
        cmd.setType(type);
        cmd.setName(name);
        cmd.setQuantity(quantity);
        cmd.setAmount(amount);
        cmd.setNote(note);
        return cmd;
    }

    private static PartnerRecoveryHandleCmd handleCmd(String handler, String note) {
        PartnerRecoveryHandleCmd cmd = new PartnerRecoveryHandleCmd();
        cmd.setHandler(handler);
        cmd.setNote(note);
        return cmd;
    }

    private static String daysFromNow(long days) {
        return PortalTradeCalc.formatDate(LocalDate.now().plusDays(days));
    }

    private static FePartner partner(Long id, String status, String shortName, String roles) {
        FePartner p = new FePartner();
        p.setId(id);
        p.setStatus(status);
        p.setShortName(shortName);
        p.setRoles(roles);
        p.setVersion(1);
        return p;
    }

    private static FePartnerPurchaseOrder transitOrder(String poNo, String totalAmount) {
        FePartnerPurchaseOrder o = new FePartnerPurchaseOrder();
        o.setPoNo(poNo);
        o.setStatus("confirmed");
        o.setTotalAmount(new BigDecimal(totalAmount));
        return o;
    }

    private static FePartnerInvoice invoice(String status) {
        FePartnerInvoice i = new FePartnerInvoice();
        i.setStatus(status);
        return i;
    }

    private static FePartnerPaymentPlan payment(String status, String amount) {
        FePartnerPaymentPlan p = new FePartnerPaymentPlan();
        p.setStatus(status);
        p.setAmount(new BigDecimal(amount));
        return p;
    }

    private static FePartnerIncentiveAccrual accrual(String payoutStatus, String amount) {
        FePartnerIncentiveAccrual a = new FePartnerIncentiveAccrual();
        a.setPayoutStatus(payoutStatus);
        a.setAccrualAmount(new BigDecimal(amount));
        return a;
    }

    private static FePartnerPriceProtection protection(String status, String diffAmount) {
        FePartnerPriceProtection p = new FePartnerPriceProtection();
        p.setStatus(status);
        p.setDiffAmount(new BigDecimal(diffAmount));
        return p;
    }

    private static FePartnerSensitiveChange sensitive(String status) {
        FePartnerSensitiveChange s = new FePartnerSensitiveChange();
        s.setStatus(status);
        return s;
    }

    private static FePartnerReviewPlan review(String status) {
        FePartnerReviewPlan r = new FePartnerReviewPlan();
        r.setStatus(status);
        return r;
    }

    private static FePartnerQbrReview qbr(String itemsJson) {
        FePartnerQbrReview q = new FePartnerQbrReview();
        q.setItems(itemsJson);
        return q;
    }

    private Long seedCase(Long partnerId, String status, String retainStrategy) {
        FePartnerExitCase c = new FePartnerExitCase();
        c.setExitNo("EX-SEED");
        c.setPartnerId(partnerId);
        c.setType("voluntary");
        c.setReason("种子原因");
        c.setStatus(status);
        c.setInitiator("张三");
        c.setInitiatedAt(daysFromNow(0));
        c.setRetainStrategy(retainStrategy);
        c.setVersion(1);
        c.setDelFlag("0");
        return exitCaseRepo.insert(c);
    }

    private Long seedSuccessor(Long exitId, Long partnerId, Long successorId, String status, BigDecimal share) {
        FePartnerSuccessorPlan s = new FePartnerSuccessorPlan();
        s.setExitId(exitId);
        s.setPartnerId(partnerId);
        s.setSuccessorId(successorId);
        s.setCategory("region");
        s.setShare(share);
        s.setStatus(status);
        s.setNote("种子说明");
        s.setCreatedAt(daysFromNow(0));
        s.setVersion(1);
        s.setDelFlag("0");
        return successorRepo.insert(s);
    }

    private Long seedRecovery(Long exitId, Long partnerId, String status, String name) {
        FePartnerRecoveryItem r = new FePartnerRecoveryItem();
        r.setExitId(exitId);
        r.setPartnerId(partnerId);
        r.setType("inventory");
        r.setName(name);
        r.setQuantity(1);
        r.setAmount(BigDecimal.ONE);
        r.setStatus(status);
        r.setVersion(1);
        r.setDelFlag("0");
        return recoveryRepo.insert(r);
    }

    // ==================== fake 仓储（三资源 CRUD） ====================

    private static final class FakeExitCaseRepository implements FePartnerExitCaseRepository {
        private final Map<Long, FePartnerExitCase> rows = new LinkedHashMap<>();
        private long idSeq = 6600L;
        boolean failNextUpdate;
        int lastPageNum;
        int lastPageSize;

        private List<FePartnerExitCase> alive() {
            return rows.values().stream().filter(c -> !"1".equals(c.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerExitCase> selectPage(int pageNum, int pageSize, FePartnerExitCaseQuery query) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            List<FePartnerExitCase> list = alive().stream()
                    .filter(c -> query.getPartnerId() == null || query.getPartnerId().equals(c.getPartnerId()))
                    .filter(c -> query.getStatus() == null || query.getStatus().equals(c.getStatus()))
                    .filter(c -> query.getType() == null || query.getType().equals(c.getType()))
                    .collect(Collectors.toList());
            int total = list.size();
            int from = Math.min((pageNum - 1) * pageSize, total);
            int to = Math.min(from + pageSize, total);
            return PageResult.of(new ArrayList<>(list.subList(from, to)), total, pageNum, pageSize);
        }

        @Override
        public FePartnerExitCase selectById(Long id) {
            FePartnerExitCase stored = rows.get(id);
            return stored == null || "1".equals(stored.getDelFlag()) ? null : copy(stored);
        }

        @Override
        public List<FePartnerExitCase> selectByPartnerId(Long partnerId) {
            return alive().stream().filter(c -> partnerId.equals(c.getPartnerId())).map(FakeExitCaseRepository::copy)
                    .collect(Collectors.toList());
        }

        @Override
        public Long insert(FePartnerExitCase entity) {
            if (entity.getId() == null) {
                entity.setId(++idSeq);
            }
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerExitCase entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerExitCase stored = rows.get(entity.getId());
            if (stored == null || !stored.getVersion().equals(entity.getVersion())) {
                return 0;
            }
            entity.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), copy(entity));
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int n = 0;
            for (Long id : ids) {
                FePartnerExitCase c = rows.get(id);
                if (c != null && !"1".equals(c.getDelFlag())) {
                    c.setDelFlag("1");
                    n++;
                }
            }
            return n;
        }

        private static FePartnerExitCase copy(FePartnerExitCase s) {
            FePartnerExitCase d = new FePartnerExitCase();
            d.setId(s.getId());
            d.setExitNo(s.getExitNo());
            d.setPartnerId(s.getPartnerId());
            d.setType(s.getType());
            d.setReason(s.getReason());
            d.setStatus(s.getStatus());
            d.setInitiator(s.getInitiator());
            d.setInitiatedAt(s.getInitiatedAt());
            d.setRetainStrategy(s.getRetainStrategy());
            d.setApprover(s.getApprover());
            d.setApprovedAt(s.getApprovedAt());
            d.setOpinion(s.getOpinion());
            d.setStartedAt(s.getStartedAt());
            d.setCompletedAt(s.getCompletedAt());
            d.setCompleteNote(s.getCompleteNote());
            d.setCancelledAt(s.getCancelledAt());
            d.setCancelOperator(s.getCancelOperator());
            d.setCancelReason(s.getCancelReason());
            d.setVersion(s.getVersion());
            d.setDelFlag(s.getDelFlag());
            return d;
        }
    }

    private static final class FakeSuccessorPlanRepository implements FePartnerSuccessorPlanRepository {
        private final Map<Long, FePartnerSuccessorPlan> rows = new LinkedHashMap<>();
        private long idSeq = 6700L;
        boolean failNextUpdate;
        boolean failNextDelete;
        int lastPageNum;
        int lastPageSize;

        private List<FePartnerSuccessorPlan> alive() {
            return rows.values().stream().filter(s -> !"1".equals(s.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerSuccessorPlan> selectPage(int pageNum, int pageSize, FePartnerSuccessorPlanQuery query) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            List<FePartnerSuccessorPlan> list = alive().stream()
                    .filter(s -> query.getExitId() == null || query.getExitId().equals(s.getExitId()))
                    .filter(s -> query.getPartnerId() == null || query.getPartnerId().equals(s.getPartnerId()))
                    .filter(s -> query.getSuccessorId() == null || query.getSuccessorId().equals(s.getSuccessorId()))
                    .filter(s -> query.getStatus() == null || query.getStatus().equals(s.getStatus()))
                    .filter(s -> query.getCategory() == null || query.getCategory().equals(s.getCategory()))
                    .collect(Collectors.toList());
            int total = list.size();
            int from = Math.min((pageNum - 1) * pageSize, total);
            int to = Math.min(from + pageSize, total);
            return PageResult.of(new ArrayList<>(list.subList(from, to)), total, pageNum, pageSize);
        }

        @Override
        public FePartnerSuccessorPlan selectById(Long id) {
            FePartnerSuccessorPlan stored = rows.get(id);
            return stored == null || "1".equals(stored.getDelFlag()) ? null : copy(stored);
        }

        @Override
        public List<FePartnerSuccessorPlan> selectByExitId(Long exitId) {
            return alive().stream().filter(s -> exitId.equals(s.getExitId())).map(FakeSuccessorPlanRepository::copy)
                    .collect(Collectors.toList());
        }

        @Override
        public Long insert(FePartnerSuccessorPlan entity) {
            if (entity.getId() == null) {
                entity.setId(++idSeq);
            }
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerSuccessorPlan entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerSuccessorPlan stored = rows.get(entity.getId());
            if (stored == null || !stored.getVersion().equals(entity.getVersion())) {
                return 0;
            }
            entity.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), copy(entity));
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            if (failNextDelete) {
                failNextDelete = false;
                return 0;
            }
            int n = 0;
            for (Long id : ids) {
                FePartnerSuccessorPlan s = rows.get(id);
                if (s != null && !"1".equals(s.getDelFlag())) {
                    s.setDelFlag("1");
                    n++;
                }
            }
            return n;
        }

        private static FePartnerSuccessorPlan copy(FePartnerSuccessorPlan s) {
            FePartnerSuccessorPlan d = new FePartnerSuccessorPlan();
            d.setId(s.getId());
            d.setExitId(s.getExitId());
            d.setPartnerId(s.getPartnerId());
            d.setSuccessorId(s.getSuccessorId());
            d.setCategory(s.getCategory());
            d.setShare(s.getShare());
            d.setStatus(s.getStatus());
            d.setNote(s.getNote());
            d.setCreatedAt(s.getCreatedAt());
            d.setConfirmedAt(s.getConfirmedAt());
            d.setVersion(s.getVersion());
            d.setDelFlag(s.getDelFlag());
            return d;
        }
    }

    private static final class FakeRecoveryItemRepository implements FePartnerRecoveryItemRepository {
        private final Map<Long, FePartnerRecoveryItem> rows = new LinkedHashMap<>();
        private long idSeq = 6800L;
        boolean failNextUpdate;
        int lastPageNum;
        int lastPageSize;

        private List<FePartnerRecoveryItem> alive() {
            return rows.values().stream().filter(r -> !"1".equals(r.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerRecoveryItem> selectPage(int pageNum, int pageSize, FePartnerRecoveryItemQuery query) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            List<FePartnerRecoveryItem> list = alive().stream()
                    .filter(r -> query.getExitId() == null || query.getExitId().equals(r.getExitId()))
                    .filter(r -> query.getPartnerId() == null || query.getPartnerId().equals(r.getPartnerId()))
                    .filter(r -> query.getStatus() == null || query.getStatus().equals(r.getStatus()))
                    .filter(r -> query.getType() == null || query.getType().equals(r.getType()))
                    .collect(Collectors.toList());
            int total = list.size();
            int from = Math.min((pageNum - 1) * pageSize, total);
            int to = Math.min(from + pageSize, total);
            return PageResult.of(new ArrayList<>(list.subList(from, to)), total, pageNum, pageSize);
        }

        @Override
        public FePartnerRecoveryItem selectById(Long id) {
            FePartnerRecoveryItem stored = rows.get(id);
            return stored == null || "1".equals(stored.getDelFlag()) ? null : copy(stored);
        }

        @Override
        public List<FePartnerRecoveryItem> selectByExitId(Long exitId) {
            return alive().stream().filter(r -> exitId.equals(r.getExitId())).map(FakeRecoveryItemRepository::copy)
                    .collect(Collectors.toList());
        }

        @Override
        public Long insert(FePartnerRecoveryItem entity) {
            if (entity.getId() == null) {
                entity.setId(++idSeq);
            }
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerRecoveryItem entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerRecoveryItem stored = rows.get(entity.getId());
            if (stored == null || !stored.getVersion().equals(entity.getVersion())) {
                return 0;
            }
            entity.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), copy(entity));
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int n = 0;
            for (Long id : ids) {
                FePartnerRecoveryItem r = rows.get(id);
                if (r != null && !"1".equals(r.getDelFlag())) {
                    r.setDelFlag("1");
                    n++;
                }
            }
            return n;
        }

        private static FePartnerRecoveryItem copy(FePartnerRecoveryItem s) {
            FePartnerRecoveryItem d = new FePartnerRecoveryItem();
            d.setId(s.getId());
            d.setExitId(s.getExitId());
            d.setPartnerId(s.getPartnerId());
            d.setType(s.getType());
            d.setName(s.getName());
            d.setQuantity(s.getQuantity());
            d.setAmount(s.getAmount());
            d.setStatus(s.getStatus());
            d.setHandler(s.getHandler());
            d.setNote(s.getNote());
            d.setSettledAt(s.getSettledAt());
            d.setVersion(s.getVersion());
            d.setDelFlag(s.getDelFlag());
            return d;
        }
    }
}
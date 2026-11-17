package org.flowengine.partner.application.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerWorkflowHandleCmd;
import org.flowengine.partner.application.service.impl.FePartnerWorkflowServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerApprovalTask;
import org.flowengine.partner.domain.entity.FePartnerApprovalTrail;
import org.flowengine.partner.domain.query.FePartnerApprovalTaskQuery;
import org.flowengine.partner.domain.repository.FePartnerApprovalTaskRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 伙伴统一审批待办单元测试（05 卷 §5.9 E6 X3：SLA 派生＋内存排序分页 / handle 四分支守卫序＋SoD＋轨迹追加＋成功文案）。
 * 20261116-chenweihua：仓储用 Mockito mock（无 version，不做乐观锁）；SLA 用相对日期保确定性。
 *
 * @author chenweihua
 * @date 2026-11-16
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerWorkflowServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long PARTNER_ID = 9001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final ObjectMapper JSON = new ObjectMapper();

    private final FePartnerApprovalTaskRepository taskRepo = mock(FePartnerApprovalTaskRepository.class);
    private final FePartnerWorkflowServiceImpl service = new FePartnerWorkflowServiceImpl(taskRepo);

    // ==================== SLA 排序 + 分页 ====================

    @Test
    void pageTask_sortsBySlaWeightThenRemainDays() {
        FePartnerApprovalTask overdue = task(9261L, "admission", "in_progress", daysAgo(10));
        FePartnerApprovalTask due = task(9262L, "purchase_order", "in_progress", daysAgo(2));
        FePartnerApprovalTask normal = task(9263L, "contract", "in_progress", daysAgo(1));
        FePartnerApprovalTask closed = task(9264L, "admission", "approved", daysAgo(1));
        when(taskRepo.selectList(any())).thenReturn(List.of(closed, normal, due, overdue));

        PageResult<FePartnerApprovalTask> page = service.pageTask(1, 10, new FePartnerApprovalTaskQuery());

        assertEquals(4L, page.getTotal());
        List<FePartnerApprovalTask> rows = page.getRows();
        assertEquals(9261L, rows.get(0).getId());
        assertEquals("overdue", rows.get(0).getSlaResult());
        assertEquals(9262L, rows.get(1).getId());
        assertEquals("due", rows.get(1).getSlaResult());
        assertEquals(9263L, rows.get(2).getId());
        assertEquals("normal", rows.get(2).getSlaResult());
        assertEquals(9264L, rows.get(3).getId());
    }

    @Test
    void pageTask_slicesInMemory() {
        FePartnerApprovalTask overdue = task(9261L, "admission", "in_progress", daysAgo(10));
        FePartnerApprovalTask due = task(9262L, "purchase_order", "in_progress", daysAgo(2));
        FePartnerApprovalTask normal = task(9263L, "contract", "in_progress", daysAgo(1));
        FePartnerApprovalTask closed = task(9264L, "admission", "approved", daysAgo(1));
        when(taskRepo.selectList(any())).thenReturn(List.of(closed, normal, due, overdue));

        PageResult<FePartnerApprovalTask> p1 = service.pageTask(1, 2, new FePartnerApprovalTaskQuery());
        assertEquals(4L, p1.getTotal());
        assertEquals(2, p1.getRows().size());
        assertEquals(9261L, p1.getRows().get(0).getId());
        assertEquals(9262L, p1.getRows().get(1).getId());

        PageResult<FePartnerApprovalTask> p2 = service.pageTask(2, 2, new FePartnerApprovalTaskQuery());
        assertEquals(2, p2.getRows().size());
        assertEquals(9263L, p2.getRows().get(0).getId());
        assertEquals(9264L, p2.getRows().get(1).getId());
    }

    @Test
    void pageTask_normalizesPaging() {
        List<FePartnerApprovalTask> all = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            all.add(task(9300L + i, "admission", "in_progress", daysAgo(0)));
        }
        when(taskRepo.selectList(any())).thenReturn(all);

        PageResult<FePartnerApprovalTask> page = service.pageTask(0, 0, new FePartnerApprovalTaskQuery());
        assertEquals(15L, page.getTotal());
        assertEquals(10, page.getRows().size());

        PageResult<FePartnerApprovalTask> capped = service.pageTask(1, 9999, new FePartnerApprovalTaskQuery());
        assertEquals(15, capped.getRows().size());
    }

    // ==================== handle 公共守卫 ====================

    @Test
    void handle_nullCmd_throws() {
        assertEquals("审批处理信息不能为空",
            assertThrows(ServiceException.class, () -> service.handle(9261L, null)).getMessage());
        verify(taskRepo, never()).update(any());
    }

    @Test
    void handle_badAction_throws() {
        assertEquals("审批动作非法",
            assertThrows(ServiceException.class,
                () -> service.handle(9261L, handleCmd("escalate", "王五", "意见"))).getMessage());
        verify(taskRepo, never()).update(any());
    }

    @Test
    void handle_taskNotFound_throws() {
        when(taskRepo.selectById(9261L)).thenReturn(null);
        assertEquals("审批单不存在",
            assertThrows(ServiceException.class,
                () -> service.handle(9261L, handleCmd("approve", "王五", "同意"))).getMessage());

        assertEquals("审批单不存在",
            assertThrows(ServiceException.class,
                () -> service.handle(null, handleCmd("approve", "王五", "同意"))).getMessage());
        verify(taskRepo, never()).update(any());
    }

    // ==================== approve ====================

    @Test
    void approve_guardSequence() {
        when(taskRepo.selectById(9261L)).thenReturn(task(9261L, "admission", "approved", daysAgo(1)));
        assertEquals("该单据已处理，无法重复审批",
            assertThrows(ServiceException.class,
                () -> service.handle(9261L, handleCmd("approve", "王五", "同意"))).getMessage());

        when(taskRepo.selectById(9262L)).thenReturn(openTask(9262L, "admission", "张三", "准入审批"));
        assertEquals("请填写审批人",
            assertThrows(ServiceException.class,
                () -> service.handle(9262L, handleCmd("approve", "  ", "同意"))).getMessage());
        assertEquals("审批人不能与提交人相同（不相容职务分离）",
            assertThrows(ServiceException.class,
                () -> service.handle(9262L, handleCmd("approve", "张三", "同意"))).getMessage());
        assertEquals("请填写审批意见",
            assertThrows(ServiceException.class,
                () -> service.handle(9262L, handleCmd("approve", "王五", "  "))).getMessage());
        verify(taskRepo, never()).update(any());
    }

    @Test
    void approve_success_appendsTrailAndReturnsText() {
        FePartnerApprovalTask t = openTask(9261L, "admission", "张三", "准入审批");
        when(taskRepo.selectById(9261L)).thenReturn(t);
        when(taskRepo.update(any())).thenReturn(1);

        String text;
        try (MockedStatic<LoginHelper> login = loginAs()) {
            text = service.handle(9261L, handleCmd("approve", " 王五 ", " 同意准入 "));
        }

        assertEquals("审批通过：准入审批", text);
        assertEquals("approved", t.getStatus());
        assertEquals("tester", t.getUpdateBy());
        FePartnerApprovalTrail[] trail = JSON.readValue(t.getTrail(), FePartnerApprovalTrail[].class);
        assertEquals(2, trail.length);
        FePartnerApprovalTrail last = trail[1];
        assertEquals("王五", last.getActor());
        assertEquals("审批通过", last.getAction());
        assertEquals("同意准入", last.getOpinion());
        assertEquals("采购经理审批", last.getNode());
        assertEquals(LocalDate.now().toString(), last.getAt());
    }

    // ==================== reject ====================

    @Test
    void reject_guardSequence_allowsSelfReject() {
        when(taskRepo.selectById(9261L)).thenReturn(task(9261L, "admission", "rejected", daysAgo(1)));
        assertEquals("该单据已处理，无法重复审批",
            assertThrows(ServiceException.class,
                () -> service.handle(9261L, handleCmd("reject", "王五", "不行"))).getMessage());

        when(taskRepo.selectById(9262L)).thenReturn(openTask(9262L, "admission", "张三", "准入审批"));
        assertEquals("请填写审批人",
            assertThrows(ServiceException.class,
                () -> service.handle(9262L, handleCmd("reject", null, "不行"))).getMessage());
        assertEquals("请填写驳回原因",
            assertThrows(ServiceException.class,
                () -> service.handle(9262L, handleCmd("reject", "王五", "  "))).getMessage());
        verify(taskRepo, never()).update(any());
    }

    @Test
    void reject_success_submitterMayReject() {
        FePartnerApprovalTask t = openTask(9261L, "admission", "张三", "准入审批");
        when(taskRepo.selectById(9261L)).thenReturn(t);
        when(taskRepo.update(any())).thenReturn(1);

        // 驳回不校验 SoD：提交人本人也可驳回
        String text = service.handle(9261L, handleCmd("reject", "张三", "材料不齐"));

        assertEquals("已驳回：准入审批", text);
        assertEquals("rejected", t.getStatus());
        FePartnerApprovalTrail[] trail = JSON.readValue(t.getTrail(), FePartnerApprovalTrail[].class);
        assertEquals("审批驳回", trail[trail.length - 1].getAction());
        assertEquals("材料不齐", trail[trail.length - 1].getOpinion());
    }

    // ==================== delegate ====================

    @Test
    void delegate_guardSequence() {
        when(taskRepo.selectById(9261L)).thenReturn(task(9261L, "admission", "delegated", daysAgo(1)));
        assertEquals("该单据已处理，无法转办",
            assertThrows(ServiceException.class,
                () -> service.handle(9261L, delegateCmd("王五", "赵六", null))).getMessage());

        when(taskRepo.selectById(9262L)).thenReturn(openTask(9262L, "admission", "张三", "准入审批"));
        assertEquals("请填写转办人",
            assertThrows(ServiceException.class,
                () -> service.handle(9262L, delegateCmd("  ", "赵六", null))).getMessage());
        assertEquals("请选择转办对象",
            assertThrows(ServiceException.class,
                () -> service.handle(9262L, delegateCmd("王五", "  ", null))).getMessage());
        verify(taskRepo, never()).update(any());
    }

    @Test
    void delegate_success_defaultOpinionAndTrail() {
        FePartnerApprovalTask t = openTask(9261L, "admission", "张三", "准入审批");
        when(taskRepo.selectById(9261L)).thenReturn(t);
        when(taskRepo.update(any())).thenReturn(1);

        String text = service.handle(9261L, delegateCmd("王五", "赵六", null));

        assertEquals("已转办给 赵六", text);
        assertEquals("delegated", t.getStatus());
        assertEquals("赵六", t.getDelegateTo());
        FePartnerApprovalTrail[] trail = JSON.readValue(t.getTrail(), FePartnerApprovalTrail[].class);
        FePartnerApprovalTrail last = trail[trail.length - 1];
        assertEquals("转办给 赵六", last.getAction());
        assertEquals("转办处理", last.getOpinion());
        assertEquals("采购经理审批", last.getNode());
    }

    // ==================== withdraw ====================

    @Test
    void withdraw_guardSequence() {
        when(taskRepo.selectById(9261L)).thenReturn(task(9261L, "admission", "withdrawn", daysAgo(1)));
        assertEquals("该单据已处理，无法撤回",
            assertThrows(ServiceException.class,
                () -> service.handle(9261L, withdrawCmd("张三", "取消"))).getMessage());

        when(taskRepo.selectById(9262L)).thenReturn(openTask(9262L, "admission", "张三", "准入审批"));
        assertEquals("仅提交人可撤回该单据",
            assertThrows(ServiceException.class,
                () -> service.handle(9262L, withdrawCmd("王五", "取消"))).getMessage());
        assertEquals("仅提交人可撤回该单据",
            assertThrows(ServiceException.class,
                () -> service.handle(9262L, withdrawCmd("  ", "取消"))).getMessage());
        assertEquals("请填写撤回原因",
            assertThrows(ServiceException.class,
                () -> service.handle(9262L, withdrawCmd("张三", "  "))).getMessage());
        verify(taskRepo, never()).update(any());
    }

    @Test
    void withdraw_success_trailUsesInitiatorNode() {
        FePartnerApprovalTask t = openTask(9261L, "admission", "张三", "准入审批");
        when(taskRepo.selectById(9261L)).thenReturn(t);
        when(taskRepo.update(any())).thenReturn(1);

        String text = service.handle(9261L, withdrawCmd("张三", " 需求取消 "));

        assertEquals("已撤回：准入审批", text);
        assertEquals("withdrawn", t.getStatus());
        FePartnerApprovalTrail[] trail = JSON.readValue(t.getTrail(), FePartnerApprovalTrail[].class);
        FePartnerApprovalTrail last = trail[trail.length - 1];
        assertEquals("撤回申请", last.getAction());
        assertEquals("需求取消", last.getOpinion());
        assertEquals("发起人", last.getNode());
    }

    // ==================== 冲突 ====================

    @Test
    void handle_conflict_throws() {
        when(taskRepo.selectById(9261L)).thenReturn(openTask(9261L, "admission", "张三", "准入审批"));
        when(taskRepo.update(any())).thenReturn(0);
        assertEquals(CONFLICT_MSG,
            assertThrows(ServiceException.class,
                () -> service.handle(9261L, handleCmd("approve", "王五", "同意"))).getMessage());
    }

    // ==================== helpers ====================

    private String daysAgo(int n) {
        return LocalDate.now().minusDays(n).toString();
    }

    private FePartnerApprovalTask task(Long id, String source, String status, String submittedAt) {
        return new FePartnerApprovalTask()
            .setId(id)
            .setBizNo("BIZ-" + id)
            .setSource(source)
            .setPartnerId(PARTNER_ID)
            .setTitle("审批单 " + id)
            .setAmount(BigDecimal.ZERO)
            .setSubmitter("张三")
            .setSubmittedAt(submittedAt)
            .setCurrentNode("采购经理审批")
            .setStatus(status)
            .setTrail("[]");
    }

    private FePartnerApprovalTask openTask(Long id, String source, String submitter, String title) {
        return task(id, source, "in_progress", LocalDate.now().toString())
            .setSubmitter(submitter)
            .setTitle(title)
            .setTrail("[{\"at\":\"2026-11-16\",\"actor\":\"" + submitter
                + "\",\"action\":\"提交申请\",\"opinion\":\"已按流程提交，请审批。\",\"node\":\"发起人\"}]");
    }

    private PartnerWorkflowHandleCmd handleCmd(String action, String actor, String opinion) {
        return new PartnerWorkflowHandleCmd().setAction(action).setActor(actor).setOpinion(opinion);
    }

    private PartnerWorkflowHandleCmd delegateCmd(String actor, String delegateTo, String opinion) {
        return handleCmd("delegate", actor, opinion).setDelegateTo(delegateTo);
    }

    private PartnerWorkflowHandleCmd withdrawCmd(String actor, String reason) {
        return handleCmd("withdraw", actor, null).setReason(reason);
    }

    private MockedStatic<LoginHelper> loginAs() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }
}

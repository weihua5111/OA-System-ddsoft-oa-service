package org.flowengine.crm.application.service;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.query.CallRecordQuery;
import org.flowengine.crm.domain.query.CustomerCareQuery;
import org.flowengine.crm.domain.query.EmailTaskQuery;
import org.flowengine.crm.domain.query.ExportRecordQuery;
import org.flowengine.crm.domain.query.FollowupQuery;
import org.flowengine.crm.domain.query.ImportRecordQuery;
import org.flowengine.crm.domain.query.SmsRecordQuery;
import org.flowengine.crm.domain.query.SmsTaskQuery;
import org.flowengine.crm.domain.query.WorkOrderQuery;
import org.flowengine.crm.domain.repository.FeCrmCallRecordRepository;
import org.flowengine.crm.domain.repository.FeCrmCustomerCareRepository;
import org.flowengine.crm.domain.repository.FeCrmEmailTaskRepository;
import org.flowengine.crm.domain.repository.FeCrmExportRecordRepository;
import org.flowengine.crm.domain.repository.FeCrmFollowupRepository;
import org.flowengine.crm.domain.repository.FeCrmImportRecordRepository;
import org.flowengine.crm.domain.repository.FeCrmSmsRecordRepository;
import org.flowengine.crm.domain.repository.FeCrmSmsTaskRepository;
import org.flowengine.crm.domain.repository.FeCrmWorkOrderRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * 20261106-chenweihua（审计 C-2）：这一批列表此前**根本没有口径**，
 * 「我的记录 / 下属记录」页签靠前端挑当前页，翻页就失效；不传 scope 的调用方看到全量。
 *
 * <p>本轮把归属列接进 {@code CrmDataScopeResolver} 之后，每张表只剩两件事要钉住：
 * ① 口径落在**哪个字段**上（各表的归属列名字不同：creator_id / caller_id / owner_id，
 * 工单更是有两个列，落错列等于筛不出数据）；
 * ② 什么情况下**必须豁免**（按业务对象取数的子页签、审核队列、页签点名了某个人的显式筛选）。
 *
 * <p>豁免是最容易被"顺手加个收敛"改坏的一类：审核队列一旦按创建人收敛，
 * 审核人就再也打不开别人提交的待审任务 —— 界面上一片空白，日志里一声不响。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class CrmRecordScopeConvergenceTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long BIZ_ID = 9001L;

    @Mock
    private FeCrmFollowupRepository followupRepository;
    @Mock
    private FeCrmCallRecordRepository callRecordRepository;
    @Mock
    private FeCrmSmsRecordRepository smsRecordRepository;
    @Mock
    private FeCrmImportRecordRepository importRecordRepository;
    @Mock
    private FeCrmExportRecordRepository exportRecordRepository;
    @Mock
    private FeCrmWorkOrderRepository workOrderRepository;
    @Mock
    private FeCrmSmsTaskRepository smsTaskRepository;
    @Mock
    private FeCrmEmailTaskRepository emailTaskRepository;
    @Mock
    private FeCrmCustomerCareRepository customerCareRepository;

    /**
     * 用「默认应答」而不是逐方法打桩：解析器不同分支读的登录态字段不一致，
     * 逐方法打桩会被 STRICT_STUBS 报「多余的桩」，用例不该关心解析器内部。
     */
    private static void asLogin(boolean superAdmin, Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, invocation -> {
            String method = invocation.getMethod().getName();
            switch (method) {
                case "isSuperAdmin":
                    return superAdmin;
                case "getUserId":
                    return ME;
                case "getDeptId":
                    return MY_DEPT;
                default:
                    return null;
            }
        })) {
            action.run();
        }
    }

    private static void asUser(Runnable action) {
        asLogin(false, action);
    }

    private static void asSuperAdmin(Runnable action) {
        asLogin(true, action);
    }

    /* ---------------- 跟进记录：口径落在 creatorId，带 bizId 豁免 ---------------- */

    @Test
    void 跟进_默认按本人收敛到creatorId() {
        when(followupRepository.selectPage(anyInt(), anyInt(), any(FollowupQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        FollowupQuery input = new FollowupQuery();
        asUser(() -> {
            new FollowupApplicationService(followupRepository, null, null, null, null).page(1, 10, input);
            assertEquals(ME, input.getCreatorId());
        });
    }

    @Test
    void 跟进_客户详情页的页签豁免收敛() {
        when(followupRepository.selectPage(anyInt(), anyInt(), any(FollowupQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        FollowupQuery input = new FollowupQuery();
        input.setBizId(BIZ_ID);
        asUser(() -> {
            new FollowupApplicationService(followupRepository, null, null, null, null).page(1, 10, input);
            assertNull(input.getCreatorId(), "按业务对象取数的子页签收敛了会把同事记的跟进藏掉");
        });
    }

    @Test
    void 跟进_下拉列表与列表同一口径() {
        when(followupRepository.selectList(any(FollowupQuery.class))).thenReturn(List.of());
        FollowupQuery input = new FollowupQuery();
        asUser(() -> {
            new FollowupApplicationService(followupRepository, null, null, null, null).list(input);
            assertEquals(ME, input.getCreatorId());
        });
    }

    /* ---------------- 通话记录：归属列叫 caller_id，槽位仍是 ownerId ---------------- */

    @Test
    void 通话_口径落在ownerId由仓储映射到caller_id() {
        when(callRecordRepository.selectPage(anyInt(), anyInt(), any(CallRecordQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        CallRecordQuery input = new CallRecordQuery();
        asUser(() -> {
            new CallRecordApplicationService(callRecordRepository).page(1, 10, input);
            assertEquals(ME, input.getOwnerId());
        });
    }

    @Test
    void 通话_超管全部记录页签不收敛() {
        when(callRecordRepository.selectPage(anyInt(), anyInt(), any(CallRecordQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        CallRecordQuery input = new CallRecordQuery();
        input.setScope("all");
        asSuperAdmin(() -> {
            new CallRecordApplicationService(callRecordRepository).page(1, 10, input);
            assertNull(input.getOwnerId());
        });
    }

    @Test
    void 通话_下属档按部门收敛() {
        when(callRecordRepository.selectPage(anyInt(), anyInt(), any(CallRecordQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        CallRecordQuery input = new CallRecordQuery();
        input.setScope("subordinate");
        asUser(() -> {
            new CallRecordApplicationService(callRecordRepository).page(1, 10, input);
            assertNull(input.getOwnerId(), "下属档按人过滤等于只看自己");
            assertEquals(MY_DEPT, input.getDeptId());
        });
    }

    /* ---------------- 短信 / 导入 / 导出记录：口径落在 creatorId ---------------- */

    @Test
    void 短信记录_口径落在creatorId() {
        when(smsRecordRepository.selectPage(anyInt(), anyInt(), any(SmsRecordQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        SmsRecordQuery input = new SmsRecordQuery();
        asUser(() -> {
            new SmsRecordApplicationService(smsRecordRepository).page(1, 10, input);
            assertEquals(ME, input.getCreatorId());
        });
    }

    @Test
    void 短信记录_带bizId的按业务对象取数豁免() {
        when(smsRecordRepository.selectPage(anyInt(), anyInt(), any(SmsRecordQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        SmsRecordQuery input = new SmsRecordQuery();
        input.setBizId(BIZ_ID);
        asUser(() -> {
            new SmsRecordApplicationService(smsRecordRepository).page(1, 10, input);
            assertNull(input.getCreatorId());
        });
    }

    @Test
    void 导入记录_口径落在creatorId() {
        when(importRecordRepository.selectPage(anyInt(), anyInt(), any(ImportRecordQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        ImportRecordQuery input = new ImportRecordQuery();
        asUser(() -> {
            new ImportRecordApplicationService(importRecordRepository).page(1, 10, input);
            assertEquals(ME, input.getCreatorId());
        });
    }

    @Test
    void 导入记录_显式选人就以选的人为准() {
        when(importRecordRepository.selectPage(anyInt(), anyInt(), any(ImportRecordQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        ImportRecordQuery input = new ImportRecordQuery();
        input.setCreatorId(OTHER);
        asUser(() -> {
            new ImportRecordApplicationService(importRecordRepository).page(1, 10, input);
            assertEquals(OTHER, input.getCreatorId(), "主管按「显式条件优先」看下属的导入记录");
        });
    }

    @Test
    void 导出记录_口径落在creatorId() {
        when(exportRecordRepository.selectPage(anyInt(), anyInt(), any(ExportRecordQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        ExportRecordQuery input = new ExportRecordQuery();
        asUser(() -> {
            new ExportRecordApplicationService(exportRecordRepository).page(1, 10, input);
            assertEquals(ME, input.getCreatorId());
        });
    }

    /* ---------------- 工单：两个归属列 ⇒ visibleToId，页签点名某人时豁免 ---------------- */

    @Test
    void 工单_默认按发起人或处理人可见() {
        when(workOrderRepository.selectPage(anyInt(), anyInt(), any(WorkOrderQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        WorkOrderQuery input = new WorkOrderQuery();
        asUser(() -> {
            new WorkOrderApplicationService(workOrderRepository, null, null).page(1, 10, input);
            assertEquals(ME, input.getVisibleToId());
        });
    }

    @Test
    void 工单_页签点名发起人时不再叠加默认口径() {
        when(workOrderRepository.selectPage(anyInt(), anyInt(), any(WorkOrderQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        WorkOrderQuery input = new WorkOrderQuery();
        input.setHandlerId(OTHER);
        asUser(() -> {
            new WorkOrderApplicationService(workOrderRepository, null, null).page(1, 10, input);
            assertNull(input.getVisibleToId(), "「我处理的」页签再叠一层默认口径等于查不出任何单子");
        });
    }

    /* ---------------- 群发任务：审核队列必须跨人可见 ---------------- */

    @Test
    void 短信群发_记录档按发起人收敛() {
        when(smsTaskRepository.selectPage(anyInt(), anyInt(), any(SmsTaskQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        SmsTaskQuery input = new SmsTaskQuery();
        asUser(() -> {
            new SmsTaskApplicationService(smsTaskRepository, null).page(1, 10, input);
            assertEquals(ME, input.getCreatorId());
        });
    }

    @Test
    void 短信群发_审核档不收敛否则审核人看不到待审单() {
        when(smsTaskRepository.selectPage(anyInt(), anyInt(), any(SmsTaskQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        SmsTaskQuery input = new SmsTaskQuery();
        input.setAuditStatus("pending");
        asUser(() -> {
            new SmsTaskApplicationService(smsTaskRepository, null).page(1, 10, input);
            assertNull(input.getCreatorId());
        });
    }

    @Test
    void 邮件群发_记录档按发起人收敛且审核档豁免() {
        when(emailTaskRepository.selectPage(anyInt(), anyInt(), any(EmailTaskQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        EmailTaskQuery records = new EmailTaskQuery();
        EmailTaskQuery audit = new EmailTaskQuery();
        audit.setAuditStatus("all");
        asUser(() -> {
            new EmailTaskApplicationService(emailTaskRepository, null).page(1, 10, records);
            new EmailTaskApplicationService(emailTaskRepository, null).page(1, 10, audit);
            assertEquals(ME, records.getCreatorId());
            assertNull(audit.getCreatorId());
        });
    }

    /* ---------------- 客户关怀：本轮新增的 owner_id / dept_id ---------------- */

    @Test
    void 客户关怀_口径落在新补的ownerId上() {
        when(customerCareRepository.selectPage(anyInt(), anyInt(), any(CustomerCareQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        CustomerCareQuery input = new CustomerCareQuery();
        asUser(() -> {
            new CustomerCareApplicationService(customerCareRepository, null, null).page(1, 10, input);
            assertEquals(ME, input.getOwnerId());
        });
    }

    @Test
    void 客户关怀_超管全部档不收敛() {
        when(customerCareRepository.selectPage(anyInt(), anyInt(), any(CustomerCareQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        CustomerCareQuery input = new CustomerCareQuery();
        input.setScope("all");
        asSuperAdmin(() -> {
            new CustomerCareApplicationService(customerCareRepository, null, null).page(1, 10, input);
            assertNull(input.getOwnerId());
            assertNull(input.getDeptId());
        });
    }
}

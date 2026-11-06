package org.flowengine.crm.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.CustomerCareCmd;
import org.flowengine.crm.domain.entity.FeCrmCallRecord;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.entity.FeCrmCustomerCare;
import org.flowengine.crm.domain.entity.FeCrmFollowup;
import org.flowengine.crm.domain.entity.FeCrmSmsRecord;
import org.flowengine.crm.domain.entity.FeCrmSmsTask;
import org.flowengine.crm.domain.entity.FeCrmWorkOrder;
import org.flowengine.crm.domain.repository.FeCrmCallRecordRepository;
import org.flowengine.crm.domain.repository.FeCrmContactRepository;
import org.flowengine.crm.domain.repository.FeCrmCustomerCareRepository;
import org.flowengine.crm.domain.repository.FeCrmCustomerRepository;
import org.flowengine.crm.domain.repository.FeCrmFollowupRepository;
import org.flowengine.crm.domain.repository.FeCrmSmsRecordRepository;
import org.flowengine.crm.domain.repository.FeCrmSmsTaskRepository;
import org.flowengine.crm.domain.repository.FeCrmWorkOrderRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261106-chenweihua（审计 C-2）：单条操作的越权收口。
 *
 * <p>列表收敛只挡住「看得见」，挡不住「改得动」——按 id 直打 detail / update
 * 走的是 {@code selectById}，仓储层只过滤 id + del_flag。这批表此前正是这个状态，
 * 而且它们存的还是通话录音链接、短信正文、跟进纪要这类敏感内容。
 *
 * <p>这里钉三个方向，缺一个都不算收口：
 * ① 别人的记录按 id 读要 403（不是「不存在」——那会让前端分不清被删还是无权）；
 * ② 同口径下该放的要放得过去：本部门、本人、超管，以及工单的受理人
 * （工单归属落在发起人和受理人两列上，只认发起人会把受理人正常处理工单的链路挡掉）；
 * ③ 群发任务**不能**加归属守卫 —— 审核页签看的是别人提交的队列，
 * 加了守卫审核人连打开一条待审任务都做不到，整条审核流程断线。
 *
 * <p>另一半是客户关怀的归属来源（{@code inheritOwnership}）：这张表自己不存归属，
 * 靠新建 / 修改时从客户档案回填。回填一旦不生效，刚补的 owner_id / dept_id
 * 就是两个恒空列，守卫和列表收敛同时失效 —— 所以和守卫放在同一个类里钉。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class CrmCommunicationWriteScopeGuardTest {

    private static final Long ID = 5001L;
    private static final Long CUSTOMER_ID = 5100L;
    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;

    @Mock
    private FeCrmFollowupRepository followupRepository;
    @Mock
    private FeCrmCallRecordRepository callRecordRepository;
    @Mock
    private FeCrmSmsRecordRepository smsRecordRepository;
    @Mock
    private FeCrmWorkOrderRepository workOrderRepository;
    @Mock
    private FeCrmSmsTaskRepository smsTaskRepository;
    @Mock
    private FeCrmCustomerCareRepository customerCareRepository;
    @Mock
    private FeCrmContactRepository contactRepository;
    @Mock
    private FeCrmCustomerRepository customerRepository;

    /**
     * 登录态用「默认应答」而不是逐方法打桩：守卫不同放行分支读的字段不一致
     * （超管只看 isSuperAdmin，归属人看 userId，同部门看 deptId），
     * 逐方法打桩会被 STRICT_STUBS 报「多余的桩」，用例不该关心守卫内部读到哪一步。
     */
    private static void asLogin(boolean superAdmin, Long userId, Long deptId, Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, invocation -> {
            String method = invocation.getMethod().getName();
            switch (method) {
                case "isSuperAdmin":
                    return superAdmin;
                case "getUserId":
                    return userId;
                case "getDeptId":
                    return deptId;
                default:
                    return null;
            }
        })) {
            action.run();
        }
    }

    private static void asUser(Runnable action) {
        asLogin(false, ME, MY_DEPT, action);
    }

    private static void asSuperAdmin(Runnable action) {
        asLogin(true, ME, MY_DEPT, action);
    }

    /** 无登录态：异步线程 / 定时任务里调单条接口，语义是「拒绝」而不是 500 */
    private static void asAnonymous(Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, invocation -> {
            throw new IllegalStateException("not logged in");
        })) {
            action.run();
        }
    }

    /* ---------------- 别人的记录：403 ---------------- */

    @Test
    void 读别人的跟进记录_403() {
        FeCrmFollowup followup = new FeCrmFollowup();
        followup.setId(ID);
        followup.setCreatorId(OTHER);
        followup.setDeptId(OTHER_DEPT);
        when(followupRepository.selectById(ID)).thenReturn(followup);
        asUser(() -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> new FollowupApplicationService(followupRepository, null, null, null, null).detail(ID));
            assertEquals(403, ex.getCode());
            assertEquals("没有权限操作该跟进记录", ex.getMessage());
        });
    }

    @Test
    void 读别人的通话记录_403() {
        FeCrmCallRecord record = new FeCrmCallRecord();
        record.setId(ID);
        record.setCallerId(OTHER);
        record.setDeptId(OTHER_DEPT);
        when(callRecordRepository.selectById(ID)).thenReturn(record);
        asUser(() -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> new CallRecordApplicationService(callRecordRepository).detail(ID));
            assertEquals(403, ex.getCode());
            assertEquals("没有权限操作该通话记录", ex.getMessage());
        });
    }

    @Test
    void 读别人的短信记录_403() {
        FeCrmSmsRecord record = new FeCrmSmsRecord();
        record.setId(ID);
        record.setCreatorId(OTHER);
        record.setDeptId(OTHER_DEPT);
        when(smsRecordRepository.selectById(ID)).thenReturn(record);
        asUser(() -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> new SmsRecordApplicationService(smsRecordRepository).detail(ID));
            assertEquals(403, ex.getCode());
            assertEquals("没有权限操作该短信记录", ex.getMessage());
        });
    }

    @Test
    void 读别人修改后的客户关怀_403() {
        // 关怀的归属是回填出来的，别人名下的客户生成的关怀不该被我按 id 打开
        when(customerCareRepository.selectById(ID)).thenReturn(care(OTHER, OTHER_DEPT));
        asUser(() -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> customerCareService().detail(ID));
            assertEquals(403, ex.getCode());
            assertEquals("没有权限操作该客户关怀", ex.getMessage());
        });
    }

    @Test
    void 改别人的跟进记录_403() {
        // 列表看不见 ≠ 改不动：收口必须同时覆盖写侧，否则缝只是换了个位置
        FeCrmFollowup followup = new FeCrmFollowup();
        followup.setId(ID);
        followup.setCreatorId(OTHER);
        followup.setDeptId(OTHER_DEPT);
        when(followupRepository.selectById(ID)).thenReturn(followup);
        asUser(() -> assertEquals(403, assertThrows(ServiceException.class,
                () -> new FollowupApplicationService(followupRepository, null, null, null, null).remove(ID)).getCode()));
    }

    /* ---------------- 同口径下必须放行 ---------------- */

    @Test
    void 同部门的通话记录_放行() {
        // 解析器的 subordinate / collaborated 降级为「本部门可见」，守卫口径必须一致，
        // 否则变成「列表点得进、详情 403」
        FeCrmCallRecord record = new FeCrmCallRecord();
        record.setId(ID);
        record.setCallerId(OTHER);
        record.setDeptId(MY_DEPT);
        when(callRecordRepository.selectById(ID)).thenReturn(record);
        asUser(() -> new CallRecordApplicationService(callRecordRepository).detail(ID));
    }

    @Test
    void 超管读别人的记录_放行() {
        FeCrmSmsRecord record = new FeCrmSmsRecord();
        record.setId(ID);
        record.setCreatorId(OTHER);
        record.setDeptId(OTHER_DEPT);
        when(smsRecordRepository.selectById(ID)).thenReturn(record);
        asSuperAdmin(() -> new SmsRecordApplicationService(smsRecordRepository).detail(ID));
    }

    @Test
    void 无登录态读记录_403而不是空指针() {
        // 守卫拿不到身份时按恒不匹配处理：宁可拒绝，不要在没有身份依据时放行
        FeCrmSmsRecord record = new FeCrmSmsRecord();
        record.setId(ID);
        record.setCreatorId(ME);
        record.setDeptId(MY_DEPT);
        when(smsRecordRepository.selectById(ID)).thenReturn(record);
        asAnonymous(() -> assertEquals(403, assertThrows(ServiceException.class,
                () -> new SmsRecordApplicationService(smsRecordRepository).detail(ID)).getCode()));
    }

    /* ---------------- 工单：受理人是第二归属位 ---------------- */

    @Test
    void 工单受理人不是我_发起人也不是我_403() {
        when(workOrderRepository.selectById(ID)).thenReturn(workOrder(OTHER, OTHER, OTHER_DEPT));
        asUser(() -> assertEquals(403, assertThrows(ServiceException.class,
                () -> workOrderService().detail(ID)).getCode()));
    }

    @Test
    void 工单受理人是我_即使跨部门也放行() {
        // 工单是跨部门流转的对象：只认发起人会把受理人正常处理工单的链路挡掉，
        // 而受理人往往在另一个部门，部门放行兜不住他
        when(workOrderRepository.selectById(ID)).thenReturn(workOrder(OTHER, ME, OTHER_DEPT));
        asUser(() -> workOrderService().detail(ID));
    }

    @Test
    void 工单发起人是我_放行() {
        when(workOrderRepository.selectById(ID)).thenReturn(workOrder(ME, OTHER, OTHER_DEPT));
        asUser(() -> workOrderService().detail(ID));
    }

    /* ---------------- 群发任务：刻意不加归属守卫 ---------------- */

    @Test
    void 审核人能打开别人提交的群发任务() {
        // 审核队列看的就是别人提交的任务；这里若加守卫，审核流程直接断线。
        // 那条链路的防线是审核动作上的岗位权限（@SaCheckPermission），不是数据归属。
        FeCrmSmsTask task = new FeCrmSmsTask();
        task.setId(ID);
        task.setCreatorId(OTHER);
        task.setDeptId(OTHER_DEPT);
        when(smsTaskRepository.selectById(ID)).thenReturn(task);
        asUser(() -> new SmsTaskApplicationService(smsTaskRepository, null).detail(ID));
    }

    /* ---------------- 客户关怀：归属从客户档案回填 ---------------- */

    @Test
    void 新建关怀时归属取自客户档案() {
        CustomerCareCmd cmd = new CustomerCareCmd();
        cmd.setCustomerId(CUSTOMER_ID);
        when(customerRepository.selectById(CUSTOMER_ID)).thenReturn(customer(OTHER, OTHER_DEPT));
        asUser(() -> {
            ArgumentCaptor<FeCrmCustomerCare> captor = ArgumentCaptor.forClass(FeCrmCustomerCare.class);
            customerCareService().create(cmd);
            verify(customerCareRepository).insert(captor.capture());
            FeCrmCustomerCare saved = captor.getValue();
            assertEquals(OTHER, saved.getOwnerId(), "归属不回填则 owner_id 恒空，收敛与守卫同时失效");
            assertEquals(OTHER_DEPT, saved.getDeptId());
        });
    }

    @Test
    void 客户查不到时归属留空而不是编一个() {
        // 回填不了就留空：静默兜成当前人会让一条无关记录永久落在自己名下，
        // 且列表里再也筛不出它真正的来源
        CustomerCareCmd cmd = new CustomerCareCmd();
        cmd.setCustomerId(CUSTOMER_ID);
        when(customerRepository.selectById(CUSTOMER_ID)).thenReturn(null);
        asUser(() -> {
            ArgumentCaptor<FeCrmCustomerCare> captor = ArgumentCaptor.forClass(FeCrmCustomerCare.class);
            customerCareService().create(cmd);
            verify(customerCareRepository).insert(captor.capture());
            assertNull(captor.getValue().getOwnerId());
            assertNull(captor.getValue().getDeptId());
        });
    }

    @Test
    void 改归属客户后关怀跟着改口径() {
        // 客户被转交后，挂在老客户名下的关怀若不重算归属，
        // 新负责人打开自己的客户却看不到对应关怀
        FeCrmCustomerCare care = care(ME, MY_DEPT);
        care.setCustomerId(CUSTOMER_ID);
        when(customerCareRepository.selectById(ID)).thenReturn(care);
        when(customerRepository.selectById(CUSTOMER_ID)).thenReturn(customer(OTHER, OTHER_DEPT));
        CustomerCareCmd cmd = new CustomerCareCmd();
        cmd.setId(ID);
        asUser(() -> {
            customerCareService().update(cmd);
            ArgumentCaptor<FeCrmCustomerCare> captor = ArgumentCaptor.forClass(FeCrmCustomerCare.class);
            verify(customerCareRepository).update(captor.capture());
            assertEquals(OTHER, captor.getValue().getOwnerId());
            assertEquals(OTHER_DEPT, captor.getValue().getDeptId());
        });
    }

    /* ---------------- 构造辅助 ---------------- */

    private CustomerCareApplicationService customerCareService() {
        return new CustomerCareApplicationService(customerCareRepository, contactRepository, customerRepository);
    }

    private WorkOrderApplicationService workOrderService() {
        return new WorkOrderApplicationService(workOrderRepository, null, null);
    }

    private static FeCrmCustomerCare care(Long ownerId, Long deptId) {
        FeCrmCustomerCare care = new FeCrmCustomerCare();
        care.setId(ID);
        care.setOwnerId(ownerId);
        care.setDeptId(deptId);
        return care;
    }

    private static FeCrmCustomer customer(Long ownerId, Long deptId) {
        FeCrmCustomer customer = new FeCrmCustomer();
        customer.setId(CUSTOMER_ID);
        customer.setOwnerId(ownerId);
        customer.setDeptId(deptId);
        return customer;
    }

    private static FeCrmWorkOrder workOrder(Long creatorId, Long handlerId, Long deptId) {
        FeCrmWorkOrder workOrder = new FeCrmWorkOrder();
        workOrder.setId(ID);
        workOrder.setCreatorId(creatorId);
        workOrder.setHandlerId(handlerId);
        workOrder.setDeptId(deptId);
        return workOrder;
    }
}

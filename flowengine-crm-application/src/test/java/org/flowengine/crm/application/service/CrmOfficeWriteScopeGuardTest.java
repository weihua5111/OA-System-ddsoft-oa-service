package org.flowengine.crm.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.domain.entity.FeCrmSchedule;
import org.flowengine.crm.domain.entity.FeCrmTask;
import org.flowengine.crm.domain.entity.FeCrmWorkReport;
import org.flowengine.crm.domain.repository.FeCrmScheduleRepository;
import org.flowengine.crm.domain.repository.FeCrmTaskRepository;
import org.flowengine.crm.domain.repository.FeCrmWorkReportRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * C-2）：办公域三个列表已有口径，本轮补单条操作的收口。
 *
 * <p>日程、任务、报告这三张表此前是「列表按负责人收敛，按 id 却谁都改得动」——
 * 日程里写的是会议内容与参与人，任务里挂着审批材料，报告正文是整段工作总结，
 * 都是不该被隔壁部门按 id 读走的内容。
 *
 * <p>另一半更要紧：这三个对象的归属都不止一列。
 * 日程与任务是「负责人 + 创建人」，报告是「提交人 + 接收人」。
 * 只认负责人会把派发的人和该批阅的人挡在自己造出来的数据之外 ——
 * 收口收成「建完就管不着」不是安全，是功能坏掉。
 * 所以两类放行都必须有用例：越权挡得住，正路走不通也会在这里红。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class CrmOfficeWriteScopeGuardTest {

    private static final Long ID = 7100L;
    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;

    @Mock
    private FeCrmScheduleRepository scheduleRepository;
    @Mock
    private FeCrmTaskRepository taskRepository;
    @Mock
    private FeCrmWorkReportRepository workReportRepository;

    /** 登录态用「默认应答」：守卫的放行分支读到哪个字段是它的实现细节，用例不该关心 */
    private static void asUser(Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, invocation -> {
            String method = invocation.getMethod().getName();
            switch (method) {
                case "isSuperAdmin":
                    return false;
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

    /* ---------------- 日程 ---------------- */

    @Test
    void 读别人的日程_403() {
        when(scheduleRepository.selectById(ID)).thenReturn(schedule(OTHER, OTHER, OTHER_DEPT));
        asUser(() -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> new ScheduleApplicationService(scheduleRepository).detail(ID));
            assertEquals(403, ex.getCode());
            assertEquals("没有权限操作该日程", ex.getMessage());
        });
    }

    @Test
    void 我创建的日程即使负责人是别人也放行() {
        // 派了别人负责，改和取消仍要归我 —— 只认负责人等于「建完就管不着」
        when(scheduleRepository.selectById(ID)).thenReturn(schedule(OTHER, ME, OTHER_DEPT));
        asUser(() -> new ScheduleApplicationService(scheduleRepository).detail(ID));
    }

    @Test
    void 同部门的日程_放行() {
        when(scheduleRepository.selectById(ID)).thenReturn(schedule(OTHER, OTHER, MY_DEPT));
        asUser(() -> new ScheduleApplicationService(scheduleRepository).detail(ID));
    }

    /* ---------------- 任务 ---------------- */

    @Test
    void 改别人的任务_403() {
        when(taskRepository.selectById(ID)).thenReturn(task(OTHER, OTHER, OTHER_DEPT));
        asUser(() -> assertEquals(403, assertThrows(ServiceException.class,
                () -> taskService().remove(ID)).getCode()));
    }

    @Test
    void 我负责的任务_放行() {
        when(taskRepository.selectById(ID)).thenReturn(task(ME, OTHER, OTHER_DEPT));
        asUser(() -> taskService().detail(ID));
    }

    @Test
    void 我派出去的任务_放行() {
        when(taskRepository.selectById(ID)).thenReturn(task(OTHER, ME, OTHER_DEPT));
        asUser(() -> taskService().detail(ID));
    }

    /* ---------------- 工作报告 ---------------- */

    @Test
    void 读与我无关的报告_403() {
        when(workReportRepository.selectById(ID)).thenReturn(report(OTHER, OTHER, OTHER_DEPT));
        asUser(() -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> new WorkReportApplicationService(workReportRepository).detail(ID));
            assertEquals(403, ex.getCode());
            assertEquals("没有权限操作该工作报告", ex.getMessage());
        });
    }

    @Test
    void 接收人是我_即批阅人可打开别人的报告() {
        // 「提交给我的」这一档就是给接收人看的；只认提交人会把批阅链路挡掉
        when(workReportRepository.selectById(ID)).thenReturn(report(OTHER, ME, OTHER_DEPT));
        asUser(() -> new WorkReportApplicationService(workReportRepository).detail(ID));
    }

    @Test
    void 我提交的报告_放行() {
        when(workReportRepository.selectById(ID)).thenReturn(report(ME, OTHER, OTHER_DEPT));
        asUser(() -> new WorkReportApplicationService(workReportRepository).detail(ID));
    }

    /* ---------------- 构造辅助 ---------------- */

    private TaskApplicationService taskService() {
        // 审批流、单据详情均不参与本用例（401/403 在 requireExists 里就抛出），置 null 即可。
        // 20261207-chenweihua：b052e399a 已移除构造器里的 ApplicationEventPublisher，参数个数改为 3 个。
        return new TaskApplicationService(taskRepository, null, null);
    }

    private static FeCrmSchedule schedule(Long ownerId, Long creatorId, Long deptId) {
        FeCrmSchedule schedule = new FeCrmSchedule();
        schedule.setId(ID);
        schedule.setOwnerId(ownerId);
        schedule.setCreatorId(creatorId);
        schedule.setDeptId(deptId);
        return schedule;
    }

    private static FeCrmTask task(Long ownerId, Long creatorId, Long deptId) {
        FeCrmTask task = new FeCrmTask();
        task.setId(ID);
        task.setOwnerId(ownerId);
        task.setCreatorId(creatorId);
        task.setDeptId(deptId);
        return task;
    }

    private static FeCrmWorkReport report(Long submitterId, Long recipientId, Long deptId) {
        FeCrmWorkReport report = new FeCrmWorkReport();
        report.setId(ID);
        report.setSubmitterId(submitterId);
        report.setRecipientId(recipientId);
        report.setDeptId(deptId);
        return report;
    }
}

package org.flowengine.hr.application.talent.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.talent.cmd.HrPerfTaskCmd;
import org.flowengine.hr.application.talent.service.impl.HrPerfTaskApplicationServiceImpl;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.talent.entity.HrPerfTask;
import org.flowengine.hr.domain.talent.repository.HrPerfIndicatorRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfPlanRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfTaskRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B3-T3 修复轮 R1 Important-2 钉死——calibrated/confirmed 终态任务
 * 通用 update 全冻结（含同状态 remark/okrRef 分支）：终态是档案系数与调薪建议依据，
 * 前端无编辑入口，防绕过漂移。删掉 update 终态守卫本用例必红（同状态分支会放行 remark）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrPerfTaskApplicationServiceImplTest {

    private static final Long TASK = 500L;

    @Mock
    private HrPerfTaskRepository perfTaskRepository;

    @Mock
    private HrPerfPlanRepository perfPlanRepository;

    @Mock
    private HrPerfIndicatorRepository perfIndicatorRepository;

    @Mock
    private HrEmployeeProjectionRepository employeeProjectionRepository;

    @InjectMocks
    private HrPerfTaskApplicationServiceImpl service;

    private HrPerfTask task(String status) {
        HrPerfTask task = new HrPerfTask();
        task.setId(TASK);
        task.setPlanId(1L);
        task.setUserId(1001L);
        task.setPeriod("2026-11");
        task.setStatus(status);
        task.setGrade("B");
        task.setRemark("原备注");
        task.setRevision(3);
        return task;
    }

    @Test
    void update_confirmed终态_同状态remark也拒绝_零写入() {
        when(perfTaskRepository.selectById(TASK)).thenReturn(task("confirmed"));
        HrPerfTaskCmd cmd = new HrPerfTaskCmd();
        cmd.setId(TASK);
        cmd.setRevision(3);
        // 不带 status（target 回落 exist.status 走同状态分支）——旧口径会放行 remark，终态冻结必须拦
        cmd.setRemark("试图改备注");
        cmd.setOkrRef("OKR-漂移");

        assertEquals("绩效任务已校准/确认，不可编辑",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        verify(perfTaskRepository, never()).updateById(any());
    }

    @Test
    void update_calibrated终态_显式同状态也拒绝_零写入() {
        when(perfTaskRepository.selectById(TASK)).thenReturn(task("calibrated"));
        HrPerfTaskCmd cmd = new HrPerfTaskCmd();
        cmd.setId(TASK);
        cmd.setRevision(3);
        cmd.setStatus("calibrated");
        cmd.setRemark("试图改备注");

        assertEquals("绩效任务已校准/确认，不可编辑",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        verify(perfTaskRepository, never()).updateById(any());
    }

    @Test
    void update_cmd无revision_回退先读值更新成功() {
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段——回退先读值作乐观锁基数，不再前置拒绝
        when(perfTaskRepository.selectById(TASK)).thenReturn(task("pending"));
        when(perfTaskRepository.updateById(any())).thenReturn(1);
        HrPerfTaskCmd cmd = new HrPerfTaskCmd();
        cmd.setId(TASK);
        cmd.setRemark("新备注");

        service.update(cmd);

        org.mockito.ArgumentCaptor<HrPerfTask> tc = org.mockito.ArgumentCaptor.forClass(HrPerfTask.class);
        verify(perfTaskRepository).updateById(tc.capture());
        assertEquals(3, tc.getValue().getRevision(), "cmd 无 revision 用先读值作乐观锁基数");
        assertEquals("新备注", tc.getValue().getRemark());
    }

    @Test
    void update_写回0行_冲突文案仍抛_回退不削弱并发语义() {
        when(perfTaskRepository.selectById(TASK)).thenReturn(task("pending"));
        when(perfTaskRepository.updateById(any())).thenReturn(0);
        HrPerfTaskCmd cmd = new HrPerfTaskCmd();
        cmd.setId(TASK);
        cmd.setRemark("新备注");

        assertEquals("数据已被其他会话修改，请刷新后重试",
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }
}

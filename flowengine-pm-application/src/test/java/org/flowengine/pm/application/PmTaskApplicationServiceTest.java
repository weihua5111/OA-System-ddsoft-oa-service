package org.flowengine.pm.application;

import org.flowengine.common.core.domain.event.TaskSyncBackEvent;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.model.entity.PmTaskDep;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.flowengine.pm.domain.repository.PmTaskDepRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * WBS 任务服务行为锁定测试（纯规则搬实体前先锁当前行为）：
 * 标题/日期校验、创建缺省、closed/冻结守卫、移动守卫、依赖类型白名单、任务中心回写投影。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmTaskApplicationServiceTest extends PmApplicationTestSupport {

    private static final Long TASK_ID = 500L;
    private static final String TASK_CONFIG = configWith("\"itemTypes\":[{\"key\":\"task\",\"name\":\"任务\",\"maxLevel\":5}]");

    @Mock
    private PmTaskRepository taskRepository;
    @Mock
    private PmTaskDepRepository depRepository;
    @Mock
    private PmProjectRepository projectRepository;

    @InjectMocks
    private PmTaskApplicationService service;

    private PmProject taskProject() {
        PmProject p = project("active");
        p.setProjectKey("SW");
        p.setConfigJson(TASK_CONFIG);
        return p;
    }

    /** create 全通路桩：项目计数器 +1 成功、无同级任务、insert 赋 id */
    private void stubCreateHappy() {
        when(permission.requireProject(PROJECT_ID)).thenReturn(taskProject());
        when(projectRepository.updateWithVersion(any(PmProject.class), eq(0))).thenReturn(1);
        when(taskRepository.selectList(any())).thenReturn(List.of());
        when(taskRepository.insert(any(PmTask.class))).thenAnswer(inv -> {
            inv.getArgument(0, PmTask.class).setId(TASK_ID);
            return 1;
        });
        when(taskRepository.updateWithVersion(any(PmTask.class), isNull())).thenReturn(1);
    }

    private PmTask createCmd(String title) {
        PmTask cmd = new PmTask();
        cmd.setProjectId(PROJECT_ID);
        cmd.setTitle(title);
        return cmd;
    }

    private PmTask existing(String statusCategory) {
        PmTask t = new PmTask();
        t.setId(TASK_ID);
        t.setProjectId(PROJECT_ID);
        t.setTitle("旧标题");
        t.setStatus("doing");
        t.setStatusCategory(statusCategory);
        t.setVersion(3);
        return t;
    }

    // ---------- create：标题 / 日期 / 缺省 ----------

    @Test
    void 创建_空白标题拒绝() {
        when(permission.requireProject(PROJECT_ID)).thenReturn(taskProject());
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(createCmd(" "), null, null));
        assertEquals("任务标题不能为空", ex.getMessage());
    }

    @Test
    void 创建_标题超300字拒绝() {
        when(permission.requireProject(PROJECT_ID)).thenReturn(taskProject());
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(createCmd("字".repeat(301)), null, null));
        assertEquals("任务标题最多 300 字", ex.getMessage());
    }

    @Test
    void 创建_结束早于开始拒绝且不动项目计数器() {
        when(permission.requireProject(PROJECT_ID)).thenReturn(taskProject());
        PmTask cmd = createCmd("任务");
        cmd.setPlannedStart(LocalDate.now().plusDays(2));
        cmd.setPlannedEnd(LocalDate.now());
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(cmd, null, null));
        assertEquals("计划结束日期不能早于开始日期", ex.getMessage());
        verify(projectRepository, never()).updateWithVersion(any(), anyInt());
    }

    @Test
    void 创建_缺省值与工期口径() {
        stubCreateHappy();
        PmTask cmd = createCmd("字".repeat(300));
        cmd.setPlannedStart(LocalDate.now());
        cmd.setPlannedEnd(LocalDate.now().plusDays(2));
        cmd.setEstimatedHours(new BigDecimal("8"));

        service.create(cmd, null, null);

        ArgumentCaptor<PmTask> captor = ArgumentCaptor.forClass(PmTask.class);
        verify(taskRepository).insert(captor.capture());
        PmTask saved = captor.getValue();
        assertEquals("P2", saved.getPriority());
        assertEquals(new BigDecimal("8"), saved.getEstimatedHours());
        assertEquals(new BigDecimal("8"), saved.getRemainingHours());
        assertEquals(BigDecimal.ZERO, saved.getConsumedHours());
        assertEquals(0, saved.getProgress());
        assertEquals("0", saved.getIsMilestone());
        assertEquals("asap", saved.getConstraintType());
        assertEquals("0", saved.getChangeFreeze());
        assertEquals(0, saved.getVersion());
        assertEquals("todo", saved.getStatus());
        assertEquals("todo", saved.getStatusCategory());
        assertEquals(3, saved.getDurationDays());
        assertEquals("SW-1", saved.getTaskCode());
    }

    @Test
    void 创建_未填日期工期按1天() {
        stubCreateHappy();
        service.create(createCmd("任务"), null, null);
        ArgumentCaptor<PmTask> captor = ArgumentCaptor.forClass(PmTask.class);
        verify(taskRepository).insert(captor.capture());
        assertEquals(1, captor.getValue().getDurationDays());
        assertEquals(BigDecimal.ZERO, captor.getValue().getEstimatedHours());
        assertEquals(BigDecimal.ZERO, captor.getValue().getRemainingHours());
    }

    // ---------- update：closed / 变更冻结 ----------

    @Test
    void 编辑_已关闭任务拒绝() {
        when(taskRepository.selectById(TASK_ID)).thenReturn(existing("closed"));
        PmTask cmd = new PmTask();
        cmd.setId(TASK_ID);
        cmd.setTitle("改名");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertEquals("已关闭任务禁编辑，请先 reopen", ex.getMessage());
    }

    @Test
    void 编辑_冻结中改期拒绝() {
        PmTask t = existing("doing");
        t.setChangeFreeze("1");
        when(taskRepository.selectById(TASK_ID)).thenReturn(t);
        PmTask cmd = new PmTask();
        cmd.setId(TASK_ID);
        cmd.setPlannedStart(LocalDate.now());
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertEquals("任务处于变更冻结中，不可改期", ex.getMessage());
    }

    @Test
    void 编辑_冻结中不改期放行() {
        PmTask t = existing("doing");
        t.setChangeFreeze("1");
        when(taskRepository.selectById(TASK_ID)).thenReturn(t);
        when(taskRepository.updateWithVersion(any(PmTask.class), eq(3))).thenReturn(1);
        PmTask cmd = new PmTask();
        cmd.setId(TASK_ID);
        cmd.setTitle("改名");
        cmd.setVersion(3);

        assertEquals(4, service.update(cmd));
    }

    // ---------- move：自身 / 子任务守卫 ----------

    @Test
    void 移动_到自身下拒绝() {
        when(taskRepository.selectById(TASK_ID)).thenReturn(existing("doing"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.move(TASK_ID, TASK_ID, null, null));
        assertEquals("不能将任务移动到自身下", ex.getMessage());
    }

    @Test
    void 移动_到子任务下拒绝() {
        PmTask t = existing("doing");
        t.setPath("/500/");
        when(taskRepository.selectById(TASK_ID)).thenReturn(t);
        PmTask child = existing("todo");
        child.setId(600L);
        child.setPath("/500/600/");
        when(taskRepository.selectById(600L)).thenReturn(child);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.move(TASK_ID, 600L, null, null));
        assertEquals("不能将任务移动到其子任务下", ex.getMessage());
    }

    // ---------- addDep：类型白名单 / 缺省 ----------

    private PmTask depTask(Long id) {
        PmTask t = new PmTask();
        t.setId(id);
        t.setProjectId(PROJECT_ID);
        t.setTaskCode("SW-" + id);
        return t;
    }

    @Test
    void 依赖_非法类型拒绝() {
        when(taskRepository.selectById(1L)).thenReturn(depTask(1L));
        when(taskRepository.selectById(2L)).thenReturn(depTask(2L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.addDep(PROJECT_ID, 1L, 2L, "XX", 0));
        assertEquals("依赖类型只能是 FS/SS/FF/SF", ex.getMessage());
    }

    @Test
    void 依赖_已存在时拒绝且文案逐字不变() {
        when(taskRepository.selectById(1L)).thenReturn(depTask(1L));
        when(taskRepository.selectById(2L)).thenReturn(depTask(2L));
        when(depRepository.countByPredIdAndSuccId(1L, 2L)).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.addDep(PROJECT_ID, 1L, 2L, "FS", 0));
        assertEquals("依赖关系已存在", ex.getMessage());
        verify(depRepository, never()).insert(any(PmTaskDep.class));
    }

    @Test
    void 依赖_缺省FS且lag缺省0() {
        when(taskRepository.selectById(1L)).thenReturn(depTask(1L));
        when(taskRepository.selectById(2L)).thenReturn(depTask(2L));
        when(depRepository.countByPredIdAndSuccId(any(), any())).thenReturn(0L);
        when(depRepository.selectByProjectId(PROJECT_ID)).thenReturn(List.of());
        when(taskRepository.selectByProjectId(PROJECT_ID)).thenReturn(List.of(depTask(1L), depTask(2L)));
        when(depRepository.insert(any(PmTaskDep.class))).thenAnswer(inv -> {
            inv.getArgument(0, PmTaskDep.class).setId(700L);
            return 1;
        });

        service.addDep(PROJECT_ID, 1L, 2L, null, null);

        ArgumentCaptor<PmTaskDep> captor = ArgumentCaptor.forClass(PmTaskDep.class);
        verify(depRepository).insert(captor.capture());
        assertEquals("FS", captor.getValue().getDepType());
        assertEquals(0, captor.getValue().getLagDays());
    }

    // ---------- applyCenterUpdate：九态 / 优先级投影 ----------

    private TaskSyncBackEvent centerEvent(Integer status, Integer priority) {
        return TaskSyncBackEvent.builder().sourceId(TASK_ID).status(status).priority(priority).build();
    }

    @Test
    void 中心回写_跨类别才改状态且优先级映射() {
        PmTask t = existing("doing");
        t.setStatus("in_progress");
        when(taskRepository.selectById(TASK_ID)).thenReturn(t);

        service.applyCenterUpdate(centerEvent(6, 4));

        ArgumentCaptor<PmTask> captor = ArgumentCaptor.forClass(PmTask.class);
        verify(taskRepository).updatePmOnly(captor.capture());
        assertEquals("done", captor.getValue().getStatus());
        assertEquals("done", captor.getValue().getStatusCategory());
        assertEquals("P0", captor.getValue().getPriority());
        assertEquals("task-center", captor.getValue().getUpdateBy());
    }

    @Test
    void 中心回写_同类别不覆盖状态key() {
        PmTask t = existing("doing");
        t.setStatus("in_progress");
        when(taskRepository.selectById(TASK_ID)).thenReturn(t);

        service.applyCenterUpdate(centerEvent(3, 1));

        ArgumentCaptor<PmTask> captor = ArgumentCaptor.forClass(PmTask.class);
        verify(taskRepository).updatePmOnly(captor.capture());
        assertNull(captor.getValue().getStatus());
        assertNull(captor.getValue().getStatusCategory());
        assertEquals("P3", captor.getValue().getPriority());
    }

    @Test
    void 中心回写_未知状态与优先级兜底() {
        when(taskRepository.selectById(TASK_ID)).thenReturn(existing("doing"));

        service.applyCenterUpdate(centerEvent(99, 2));

        ArgumentCaptor<PmTask> captor = ArgumentCaptor.forClass(PmTask.class);
        verify(taskRepository).updatePmOnly(captor.capture());
        assertNull(captor.getValue().getStatus());
        assertEquals("P2", captor.getValue().getPriority());
    }
}
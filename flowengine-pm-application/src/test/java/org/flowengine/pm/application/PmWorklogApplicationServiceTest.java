package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.entity.PmCostRecord;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmRate;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.model.entity.PmWorklog;
import org.flowengine.pm.domain.repository.PmCostRecordRepository;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmRateRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.flowengine.pm.domain.repository.PmWorklogRepository;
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
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 工时应用服务契约测试：
 * ①同人同日 draft+submitted+approved 合计 12h 硬限 / 8h 软提示（不拒绝）；
 * ②未来日期拒绝、已提交/已通过禁改、非本人禁操作；
 * ③approved 按人费率→角色费率→0 归集成本，红冲负数回退；
 * ④红冲仅 approved 可冲且不可重复；⑤任务 consumed/remaining 乐观锁联动（冲突重试一次后 409）。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmWorklogApplicationServiceTest extends PmApplicationTestSupport {

    private static final Long TASK_ID = 500L;
    private static final Long LOG_ID = 901L;
    private static final LocalDate YESTERDAY = LocalDate.now().minusDays(1);

    @Mock
    private PmWorklogRepository worklogRepository;
    @Mock
    private PmTaskRepository taskRepository;
    @Mock
    private PmRateRepository rateRepository;
    @Mock
    private PmCostRecordRepository costRecordRepository;
    @Mock
    private PmMemberRepository memberRepository;

    @InjectMocks
    private PmWorklogApplicationService service;

    private static PmWorklog cmd(BigDecimal hours, LocalDate date) {
        PmWorklog cmd = new PmWorklog();
        cmd.setProjectId(PROJECT_ID);
        cmd.setTaskId(TASK_ID);
        cmd.setWorkDate(date);
        cmd.setHours(hours);
        return cmd;
    }

    /** 库中任务：consumed=10 remaining=20 version=1 */
    private PmTask stubTask() {
        PmTask task = new PmTask();
        task.setId(TASK_ID);
        task.setProjectId(PROJECT_ID);
        task.setConsumedHours(new BigDecimal("10"));
        task.setRemainingHours(new BigDecimal("20"));
        task.setVersion(1);
        when(taskRepository.selectById(TASK_ID)).thenReturn(task);
        when(taskRepository.updateWithVersion(any(PmTask.class), anyInt())).thenReturn(1);
        return task;
    }

    /** 当日已计额度（selectDayCountHours 供 sumDayHours 聚合，P3 纯化后改桩命名端口） */
    private void stubDayHours(String... hours) {
        List<PmWorklog> logs = java.util.Arrays.stream(hours).map(h -> {
            PmWorklog w = new PmWorklog();
            w.setHours(new BigDecimal(h));
            return w;
        }).toList();
        when(worklogRepository.selectDayCountHours(any(), any(), any(), any())).thenReturn(logs);
    }

    private PmWorklog existing(String status, BigDecimal hours) {
        PmWorklog w = new PmWorklog();
        w.setId(LOG_ID);
        w.setProjectId(PROJECT_ID);
        w.setTaskId(TASK_ID);
        w.setUserId(1L);
        w.setUserName("管理员");
        w.setWorkDate(YESTERDAY);
        w.setHours(hours);
        w.setWorkType("dev");
        w.setStatus(status);
        w.setVersion(3);
        return w;
    }

    private void stubInsertAssignId() {
        when(worklogRepository.insert(any(PmWorklog.class))).thenAnswer(inv -> {
            inv.getArgument(0, PmWorklog.class).setId(LOG_ID);
            return 1;
        });
    }

    // ---------- create：日限/未来日期/联动 ----------

    @Test
    void create_happyAdjustsTaskHours() {
        stubTask();
        stubDayHours("2");
        stubInsertAssignId();

        Map<String, Object> out = service.create(cmd(new BigDecimal("4"), YESTERDAY));

        assertEquals(String.valueOf(LOG_ID), out.get("id"));
        assertFalse(out.containsKey("message"), "6h 未超 8h 软限不应携带提示");
        ArgumentCaptor<PmWorklog> log = ArgumentCaptor.forClass(PmWorklog.class);
        verify(worklogRepository).insert(log.capture());
        assertEquals("draft", log.getValue().getStatus());
        assertEquals(1L, log.getValue().getUserId());
        assertEquals("dev", log.getValue().getWorkType());
        ArgumentCaptor<PmTask> task = ArgumentCaptor.forClass(PmTask.class);
        verify(taskRepository).updateWithVersion(task.capture(), eq(1));
        assertEquals(new BigDecimal("14"), task.getValue().getConsumedHours());
        assertEquals(new BigDecimal("16"), task.getValue().getRemainingHours());
    }

    @Test
    void create_over8hSoftLimitReturnsMessageNotRejection() {
        stubTask();
        stubDayHours("5");
        stubInsertAssignId();

        Map<String, Object> out = service.create(cmd(new BigDecimal("4"), YESTERDAY));

        assertTrue(out.containsKey("message"));
        assertTrue(String.valueOf(out.get("message")).contains("8 小时"));
        verify(worklogRepository).insert(any(PmWorklog.class));
    }

    @Test
    void create_over12hHardLimitRejected() {
        stubTask();
        stubDayHours("9");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(cmd(new BigDecimal("4"), YESTERDAY)));
        assertTrue(ex.getMessage().contains("超过 12 小时硬限"));
        verify(worklogRepository, never()).insert(any(PmWorklog.class));
    }

    @Test
    void create_exactly12hAllowed() {
        stubTask();
        stubDayHours("8");
        stubInsertAssignId();

        Map<String, Object> out = service.create(cmd(new BigDecimal("4"), YESTERDAY));
        assertEquals(String.valueOf(LOG_ID), out.get("id"));
    }

    @Test
    void create_futureDateRejected() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(cmd(new BigDecimal("4"), LocalDate.now().plusDays(1))));
        assertTrue(ex.getMessage().contains("工作日期不能是未来日期"));
    }

    @Test
    void create_nonPositiveHoursRejected() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(cmd(BigDecimal.ZERO, YESTERDAY)));
        assertTrue(ex.getMessage().contains("工时必须大于 0"));
    }

    @Test
    void create_over24hRejected() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(cmd(new BigDecimal("25"), YESTERDAY)));
        assertTrue(ex.getMessage().contains("单条工时不能超过 24 小时"));
    }

    @Test
    void create_taskNotInProjectRejected() {
        PmTask task = new PmTask();
        task.setId(TASK_ID);
        task.setProjectId(999L);
        when(taskRepository.selectById(TASK_ID)).thenReturn(task);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(cmd(new BigDecimal("4"), YESTERDAY)));
        assertTrue(ex.getMessage().contains("任务不属于该项目"));
    }

    @Test
    void create_taskVersionConflictRetriesOnceThen409() {
        stubTask();
        when(taskRepository.updateWithVersion(any(PmTask.class), anyInt())).thenReturn(0);
        stubInsertAssignId();

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(cmd(new BigDecimal("4"), YESTERDAY)));
        assertEquals(409, ex.getCode());
        assertTrue(ex.getMessage().contains("任务已被其他人修改"));
        // requireTaskInProject 读 1 次 + 读-改-写冲突重读重试一次共 2 次 = 3 次读
        verify(taskRepository, times(3)).selectById(TASK_ID);
    }

    // ---------- update：禁改/日限/乐观锁 ----------

    @Test
    void update_approvedForbidden() {
        when(worklogRepository.selectById(LOG_ID)).thenReturn(existing("approved", new BigDecimal("4")));
        PmWorklog cmd = cmd(new BigDecimal("5"), YESTERDAY);
        cmd.setId(LOG_ID);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertTrue(ex.getMessage().contains("已提交或已通过的工时不可修改/删除"));
    }

    @Test
    void update_notOwnerForbidden() {
        PmWorklog w = existing("draft", new BigDecimal("4"));
        w.setUserId(2L);
        when(worklogRepository.selectById(LOG_ID)).thenReturn(w);
        PmWorklog cmd = cmd(new BigDecimal("5"), YESTERDAY);
        cmd.setId(LOG_ID);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertTrue(ex.getMessage().contains("只能操作本人的工时记录"));
    }

    @Test
    void update_hoursChangedAdjustsByDeltaAndBumpsVersion() {
        when(worklogRepository.selectById(LOG_ID)).thenReturn(existing("draft", new BigDecimal("2")));
        stubTask();
        stubDayHours("6"); // 他人/他条 6h + 新 5h = 11h ≤ 12
        when(worklogRepository.updateWithVersion(any(PmWorklog.class), eq(3))).thenReturn(1);
        PmWorklog cmd = cmd(new BigDecimal("5"), null);
        cmd.setId(LOG_ID);
        cmd.setVersion(3);

        Integer next = service.update(cmd);

        assertEquals(4, next);
        ArgumentCaptor<PmTask> task = ArgumentCaptor.forClass(PmTask.class);
        verify(taskRepository).updateWithVersion(task.capture(), eq(1));
        // 差值联动：5-2=3，不是整额 5
        assertEquals(new BigDecimal("13"), task.getValue().getConsumedHours());
        assertEquals(new BigDecimal("17"), task.getValue().getRemainingHours());
    }

    @Test
    void update_dayHardLimitOnChangedHours() {
        when(worklogRepository.selectById(LOG_ID)).thenReturn(existing("draft", new BigDecimal("2")));
        stubDayHours("9"); // 9 + 5 = 14 > 12
        PmWorklog cmd = cmd(new BigDecimal("5"), null);
        cmd.setId(LOG_ID);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertTrue(ex.getMessage().contains("超过 12 小时硬限"));
        verify(worklogRepository, never()).updateWithVersion(any(), anyInt());
    }

    @Test
    void update_versionConflictReturns409() {
        when(worklogRepository.selectById(LOG_ID)).thenReturn(existing("draft", new BigDecimal("2")));
        stubDayHours();
        when(worklogRepository.updateWithVersion(any(PmWorklog.class), eq(3))).thenReturn(0);
        PmWorklog cmd = cmd(new BigDecimal("5"), null);
        cmd.setId(LOG_ID);
        cmd.setVersion(3);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertEquals(409, ex.getCode());
        assertTrue(ex.getMessage().contains("工时已被其他人修改"));
    }

    @Test
    void update_redFlushPositiveHoursRejected() {
        PmWorklog w = existing("draft", new BigDecimal("-4"));
        w.setRedFlushOf(900L);
        when(worklogRepository.selectById(LOG_ID)).thenReturn(w);
        PmWorklog cmd = cmd(new BigDecimal("2"), null);
        cmd.setId(LOG_ID);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertTrue(ex.getMessage().contains("红冲单工时必须为负数"));
    }

    // ---------- approve：成本归集 ----------

    private PmWorklog submitted(Long userId, BigDecimal hours) {
        PmWorklog w = existing("submitted", hours);
        w.setUserId(userId);
        w.setUserName("张三");
        return w;
    }

    private static PmRate userRate(Long userId, String rate) {
        PmRate r = new PmRate();
        r.setUserId(userId);
        r.setRate(new BigDecimal(rate));
        r.setEffectiveFrom(LocalDate.now().minusDays(30));
        return r;
    }

    @Test
    void approve_collectsCostByUserRate() {
        PmWorklog w = submitted(2L, new BigDecimal("4"));
        when(worklogRepository.selectByIds(any())).thenReturn(List.of(w));
        when(worklogRepository.updateWithVersion(any(), anyInt())).thenReturn(1);
        when(rateRepository.selectAll()).thenReturn(List.of(userRate(2L, "100")));
        when(memberRepository.selectList(any())).thenReturn(List.of());

        service.approve(List.of(LOG_ID), true, null);

        ArgumentCaptor<PmWorklog> patch = ArgumentCaptor.forClass(PmWorklog.class);
        verify(worklogRepository).updateWithVersion(patch.capture(), eq(3));
        assertEquals("approved", patch.getValue().getStatus());
        assertEquals(1L, patch.getValue().getApproverId());
        ArgumentCaptor<PmCostRecord> cost = ArgumentCaptor.forClass(PmCostRecord.class);
        verify(costRecordRepository).insert(cost.capture());
        assertEquals(new BigDecimal("400.00"), cost.getValue().getAmount());
        assertEquals("labor", cost.getValue().getSubject());
        assertEquals("worklog", cost.getValue().getSource());
        assertEquals(LOG_ID, cost.getValue().getSourceId());
        assertTrue(cost.getValue().getRemark().contains("工时归集"));
    }

    @Test
    void approve_roleRateFallbackWhenNoUserRate() {
        PmWorklog w = submitted(2L, new BigDecimal("4"));
        when(worklogRepository.selectByIds(any())).thenReturn(List.of(w));
        when(worklogRepository.updateWithVersion(any(), anyInt())).thenReturn(1);
        PmRate roleRate = new PmRate();
        roleRate.setRoleCode("dev");
        roleRate.setRate(new BigDecimal("50"));
        when(rateRepository.selectAll()).thenReturn(List.of(roleRate));
        PmMember member = new PmMember();
        member.setProjectId(PROJECT_ID);
        member.setUserId(2L);
        member.setRoleCode("dev");
        when(memberRepository.selectList(any())).thenReturn(List.of(member));

        service.approve(List.of(LOG_ID), true, null);

        ArgumentCaptor<PmCostRecord> cost = ArgumentCaptor.forClass(PmCostRecord.class);
        verify(costRecordRepository).insert(cost.capture());
        assertEquals(new BigDecimal("200.00"), cost.getValue().getAmount());
    }

    @Test
    void approve_redFlushGeneratesNegativeCost() {
        PmWorklog w = submitted(2L, new BigDecimal("-4"));
        w.setRedFlushOf(900L);
        when(worklogRepository.selectByIds(any())).thenReturn(List.of(w));
        when(worklogRepository.updateWithVersion(any(), anyInt())).thenReturn(1);
        when(rateRepository.selectAll()).thenReturn(List.of(userRate(2L, "100")));
        when(memberRepository.selectList(any())).thenReturn(List.of());

        service.approve(List.of(LOG_ID), true, null);

        ArgumentCaptor<PmCostRecord> cost = ArgumentCaptor.forClass(PmCostRecord.class);
        verify(costRecordRepository).insert(cost.capture());
        assertEquals(new BigDecimal("-400.00"), cost.getValue().getAmount());
        assertTrue(cost.getValue().getRemark().contains("红冲回退"));
    }

    @Test
    void approve_rejectWithoutReasonRejected() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.approve(List.of(LOG_ID), false, " "));
        assertTrue(ex.getMessage().contains("驳回必须填写理由"));
    }

    @Test
    void approve_notSubmittedRejected() {
        when(worklogRepository.selectByIds(any())).thenReturn(List.of(existing("draft", new BigDecimal("4"))));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.approve(List.of(LOG_ID), true, null));
        assertTrue(ex.getMessage().contains("只有已提交工时可审批"));
    }

    @Test
    void approve_rejectedDoesNotCollectCost() {
        when(worklogRepository.selectByIds(any())).thenReturn(List.of(submitted(2L, new BigDecimal("4"))));
        when(worklogRepository.updateWithVersion(any(), anyInt())).thenReturn(1);

        service.approve(List.of(LOG_ID), false, "数据不实");

        ArgumentCaptor<PmWorklog> patch = ArgumentCaptor.forClass(PmWorklog.class);
        verify(worklogRepository).updateWithVersion(patch.capture(), eq(3));
        assertEquals("rejected", patch.getValue().getStatus());
        assertEquals("数据不实", patch.getValue().getRejectReason());
        verify(costRecordRepository, never()).insert(any());
    }

    // ---------- redFlush ----------

    @Test
    void redFlush_createsNegativeDraftAndReleasesTaskHours() {
        PmWorklog original = existing("approved", new BigDecimal("4"));
        original.setId(900L);
        when(worklogRepository.selectById(900L)).thenReturn(original);
        when(worklogRepository.countRedFlushOf(any(), any())).thenReturn(0L);
        stubTask();
        stubInsertAssignId();

        Long id = service.redFlush(900L);

        assertEquals(LOG_ID, id);
        ArgumentCaptor<PmWorklog> flush = ArgumentCaptor.forClass(PmWorklog.class);
        verify(worklogRepository).insert(flush.capture());
        assertEquals(new BigDecimal("-4"), flush.getValue().getHours());
        assertEquals("draft", flush.getValue().getStatus());
        assertEquals(900L, flush.getValue().getRedFlushOf());
        assertEquals(1L, flush.getValue().getUserId());
        ArgumentCaptor<PmTask> task = ArgumentCaptor.forClass(PmTask.class);
        verify(taskRepository).updateWithVersion(task.capture(), eq(1));
        assertEquals(new BigDecimal("6"), task.getValue().getConsumedHours());
        assertEquals(new BigDecimal("24"), task.getValue().getRemainingHours());
    }

    @Test
    void redFlush_notApprovedRejected() {
        when(worklogRepository.selectById(LOG_ID)).thenReturn(existing("submitted", new BigDecimal("4")));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.redFlush(LOG_ID));
        assertTrue(ex.getMessage().contains("只有已通过的工时可红冲"));
    }

    @Test
    void redFlush_duplicateRejected() {
        when(worklogRepository.selectById(LOG_ID)).thenReturn(existing("approved", new BigDecimal("4")));
        when(worklogRepository.countRedFlushOf(any(), any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.redFlush(LOG_ID));
        assertTrue(ex.getMessage().contains("不可重复红冲"));
        verify(worklogRepository, never()).insert(any(PmWorklog.class));
    }

    // ---------- submit 状态守卫（行为锁定：纯规则搬实体前先锁当前行为） ----------

    @Test
    void 提交_非本人拒绝() {
        PmWorklog w = existing("draft", new BigDecimal("4"));
        w.setUserId(2L);
        when(worklogRepository.selectByIds(any())).thenReturn(List.of(w));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(List.of(LOG_ID)));
        assertTrue(ex.getMessage().contains("只能提交本人的工时记录"));
        verify(worklogRepository, never()).updateWithVersion(any(), anyInt());
    }

    @Test
    void 提交_已提交状态拒绝并带编号() {
        when(worklogRepository.selectByIds(any())).thenReturn(List.of(existing("submitted", new BigDecimal("4"))));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(List.of(LOG_ID)));
        assertTrue(ex.getMessage().contains("只有草稿或已驳回工时可提交（#" + LOG_ID + "）"));
    }

    @Test
    void 提交_草稿与已驳回可提交() {
        PmWorklog draft = existing("draft", new BigDecimal("4"));
        PmWorklog rejected = existing("rejected", new BigDecimal("2"));
        rejected.setId(902L);
        when(worklogRepository.selectByIds(any())).thenReturn(List.of(draft, rejected));
        when(worklogRepository.updateWithVersion(any(), anyInt())).thenReturn(1);
        when(memberRepository.selectList(any())).thenReturn(List.of());

        service.submit(List.of(LOG_ID, 902L));

        ArgumentCaptor<PmWorklog> captor = ArgumentCaptor.forClass(PmWorklog.class);
        verify(worklogRepository, times(2)).updateWithVersion(captor.capture(), anyInt());
        assertEquals("submitted", captor.getAllValues().get(0).getStatus());
        assertEquals("submitted", captor.getAllValues().get(1).getStatus());
    }

    @Test
    void 创建_空工时拒绝() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(cmd(null, YESTERDAY)));
        assertTrue(ex.getMessage().contains("工时不能为空"));
    }

    // ---------- delete ----------

    @Test
    void delete_releasesOccupiedTaskHours() {
        when(worklogRepository.selectByIds(any())).thenReturn(List.of(existing("draft", new BigDecimal("4"))));
        stubTask();

        service.delete(List.of(LOG_ID));

        ArgumentCaptor<PmTask> task = ArgumentCaptor.forClass(PmTask.class);
        verify(taskRepository).updateWithVersion(task.capture(), eq(1));
        assertEquals(new BigDecimal("6"), task.getValue().getConsumedHours());
        assertEquals(new BigDecimal("24"), task.getValue().getRemainingHours());
        verify(worklogRepository).deleteByIds(List.of(LOG_ID));
    }
}
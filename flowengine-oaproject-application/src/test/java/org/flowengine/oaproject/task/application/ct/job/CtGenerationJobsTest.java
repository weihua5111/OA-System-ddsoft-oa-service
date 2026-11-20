package org.flowengine.oaproject.task.application.ct.job;

import org.flowengine.oaproject.task.domain.ct.model.Progress;
import org.flowengine.oaproject.task.domain.ct.model.Recurrence;
import org.flowengine.oaproject.task.domain.ct.model.Task;
import org.flowengine.oaproject.task.domain.ct.model.Worklog;
import org.flowengine.oaproject.task.domain.ct.repository.JobLockGateway;
import org.flowengine.oaproject.task.domain.ct.repository.ProgressRepository;
import org.flowengine.oaproject.task.domain.ct.repository.RecurrenceRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskMemberRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskRepository;
import org.flowengine.oaproject.task.domain.ct.repository.WorklogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261116-chenweihua：生成类 Job 幂等单测（ct 重构 T0-07）
 */
@Tag("dev")
class CtGenerationJobsTest {

    private JobLockGateway lockGateway;
    private RecurrenceRepository recurrenceRepository;
    private TaskRepository taskRepository;
    private TaskMemberRepository memberRepository;
    private WorklogRepository worklogRepository;
    private ProgressRepository progressRepository;
    private CtGenerationJobs jobs;

    @BeforeEach
    void setUp() {
        lockGateway = mock(JobLockGateway.class);
        recurrenceRepository = mock(RecurrenceRepository.class);
        taskRepository = mock(TaskRepository.class);
        memberRepository = mock(TaskMemberRepository.class);
        worklogRepository = mock(WorklogRepository.class);
        progressRepository = mock(ProgressRepository.class);
        jobs = new CtGenerationJobs(lockGateway, recurrenceRepository, taskRepository,
                memberRepository, worklogRepository, progressRepository);
    }

    @Test
    void lockNotAcquiredSkipsAllWork() {
        when(lockGateway.tryLock("ct_job_recurrence")).thenReturn(false);
        jobs.recurrenceJob();
        verify(recurrenceRepository, never()).findDue(any());
    }

    @Test
    void dailyRecurrenceGeneratesInstanceAndAdvancesWatermark() {
        when(lockGateway.tryLock("ct_job_recurrence")).thenReturn(true);
        LocalDate today = LocalDate.now();
        Recurrence rule = new Recurrence();
        rule.setId(5L);
        rule.setTaskId(1L);
        rule.setFreq("daily");
        rule.setIntervalNum(1);
        rule.setLastGenDate(today.minusDays(1));
        when(recurrenceRepository.findDue(today)).thenReturn(List.of(rule));
        Task source = Task.create("每日站会", "TASK", 1L, "000000");
        source.setId(1L);
        source.setOwnerId(1L);
        when(taskRepository.findById(1L)).thenReturn(source);
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            t.setId(99L);
            return 99L;
        });
        jobs.recurrenceJob();
        verify(taskRepository).save(any(Task.class));
        verify(memberRepository).save(any());
        assertEquals(today, rule.getLastGenDate());
        verify(recurrenceRepository).save(rule);
    }

    @Test
    void weeklyRecurrenceSkipsWrongDay() {
        when(lockGateway.tryLock("ct_job_recurrence")).thenReturn(true);
        LocalDate today = LocalDate.now();
        Recurrence rule = new Recurrence();
        rule.setTaskId(1L);
        rule.setFreq("weekly");
        rule.setIntervalNum(1);
        // 与今天不同的星期几 → 不生成
        rule.setDayOfWeek(today.getDayOfWeek().getValue() % 7 + 1);
        when(recurrenceRepository.findDue(today)).thenReturn(List.of(rule));
        jobs.recurrenceJob();
        verify(taskRepository, never()).save(any());
    }

    @Test
    void digestPrefillsFromWorklogAndDedups() {
        when(lockGateway.tryLock("ct_job_report_digest")).thenReturn(true);
        LocalDate today = LocalDate.now();
        Worklog w = new Worklog();
        w.setUserId(1L);
        w.setTaskId(10L);
        w.setWorkDate(today);
        w.setHours(new BigDecimal("3.5"));
        w.setContent("完成接口联调");
        w.setTenantId("000000");
        when(worklogRepository.findByWorkDate(today)).thenReturn(List.of(w));
        Task t = Task.create("联调任务", "TASK", 1L, "000000");
        t.setId(10L);
        when(taskRepository.findByIds(any())).thenReturn(List.of(t));
        when(progressRepository.findByAuthorAndWorkDate(1L, today)).thenReturn(List.of());
        jobs.reportDigestJob();
        verify(progressRepository).save(any(Progress.class));

        // 已有同任务日报 → 不重复生成
        Progress existing = new Progress();
        existing.setTaskId(10L);
        existing.setReportKind("daily");
        when(progressRepository.findByAuthorAndWorkDate(1L, today)).thenReturn(List.of(existing));
        jobs.reportDigestJob();
        verify(progressRepository, org.mockito.Mockito.times(1)).save(any(Progress.class));
    }
}
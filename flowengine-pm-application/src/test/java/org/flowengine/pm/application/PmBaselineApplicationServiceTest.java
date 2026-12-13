package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.entity.PmBaseline;
import org.flowengine.pm.domain.model.entity.PmBaselineItem;
import org.flowengine.pm.domain.model.entity.PmChange;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmMilestone;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmBaselineItemRepository;
import org.flowengine.pm.domain.repository.PmBaselineRepository;
import org.flowengine.pm.domain.repository.PmChangeRepository;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmMilestoneRepository;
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
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 基线应用服务契约测试：
 * ①freeze/reset 全量快照任务四要素 + 里程碑单日节点，version_no 项目内递增；
 * ②reset 必须挂已批准（approved）变更单，否则拒绝——防绕过变更控制私改基准；
 * ③compare 偏差天数 = 当前 planned_end − 基线 planned_end，已删对象标记；
 * ④delete 明细随头同批逻辑删。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmBaselineApplicationServiceTest extends PmApplicationTestSupport {

    private static final Long BASELINE_ID = 801L;
    private static final Long CHANGE_ID = 800L;
    private static final LocalDate BASE_END = LocalDate.now().minusDays(10);

    @Mock
    private PmBaselineRepository baselineRepository;
    @Mock
    private PmBaselineItemRepository baselineItemRepository;
    @Mock
    private PmTaskRepository taskRepository;
    @Mock
    private PmMilestoneRepository milestoneRepository;
    @Mock
    private PmChangeRepository changeRepository;
    @Mock
    private PmMemberRepository memberRepository;

    @InjectMocks
    private PmBaselineApplicationService service;

    private void stubSnapshotSources() {
        when(permission.requireProject(PROJECT_ID)).thenReturn(project("active"));
        PmBaseline old = new PmBaseline();
        old.setVersionNo(2);
        when(baselineRepository.selectByProjectId(PROJECT_ID)).thenReturn(List.of(old));
        when(baselineRepository.insert(any(PmBaseline.class))).thenAnswer(inv -> {
            inv.getArgument(0, PmBaseline.class).setId(BASELINE_ID);
            return 1;
        });
        PmTask task = new PmTask();
        task.setId(11L);
        task.setTitle("开发");
        task.setPlannedStart(BASE_END.minusDays(5));
        task.setPlannedEnd(BASE_END);
        task.setDurationDays(5);
        task.setEstimatedHours(new BigDecimal("40"));
        when(taskRepository.selectByProjectId(PROJECT_ID)).thenReturn(List.of(task));
        PmMilestone milestone = new PmMilestone();
        milestone.setId(21L);
        milestone.setName("上线");
        milestone.setPlannedDate(BASE_END);
        when(milestoneRepository.selectByProjectId(PROJECT_ID)).thenReturn(List.of(milestone));
    }

    private PmChange change(String status) {
        PmChange c = new PmChange();
        c.setId(CHANGE_ID);
        c.setProjectId(PROJECT_ID);
        c.setStatus(status);
        return c;
    }

    // ---------- freeze ----------

    @Test
    void freeze_snapshotsTasksAndMilestonesWithNextVersion() {
        stubSnapshotSources();
        when(memberRepository.selectByProjectId(PROJECT_ID)).thenReturn(List.of());

        Long id = service.freeze(PROJECT_ID, null, null);

        assertEquals(BASELINE_ID, id);
        ArgumentCaptor<PmBaseline> baseline = ArgumentCaptor.forClass(PmBaseline.class);
        verify(baselineRepository).insert(baseline.capture());
        assertEquals(3, baseline.getValue().getVersionNo());
        assertEquals("基线 V3", baseline.getValue().getName());
        assertNull(baseline.getValue().getChangeId());
        assertEquals(1L, baseline.getValue().getFrozenId());

        ArgumentCaptor<PmBaselineItem> items = ArgumentCaptor.forClass(PmBaselineItem.class);
        verify(baselineItemRepository, times(2)).insert(items.capture());
        PmBaselineItem taskItem = items.getAllValues().get(0);
        assertEquals("task", taskItem.getObjectType());
        assertEquals(11L, taskItem.getObjectId());
        assertEquals(BASE_END.minusDays(5), taskItem.getPlannedStart());
        assertEquals(BASE_END, taskItem.getPlannedEnd());
        assertEquals(5, taskItem.getDurationDays());
        assertEquals(new BigDecimal("40"), taskItem.getEstimatedHours());
        // 里程碑单日节点：起止同 planned_date，工期 0
        PmBaselineItem milestoneItem = items.getAllValues().get(1);
        assertEquals("milestone", milestoneItem.getObjectType());
        assertEquals(BASE_END, milestoneItem.getPlannedStart());
        assertEquals(BASE_END, milestoneItem.getPlannedEnd());
        assertEquals(0, milestoneItem.getDurationDays());
        verify(activityRecorder).record(eq(PROJECT_ID), eq("baseline"), eq(BASELINE_ID), eq("freeze"), anyList());
    }

    @Test
    void freeze_notifiesEveryMember() {
        stubSnapshotSources();
        PmMember m1 = new PmMember();
        m1.setUserId(1L);
        PmMember m2 = new PmMember();
        m2.setUserId(2L);
        when(memberRepository.selectByProjectId(PROJECT_ID)).thenReturn(List.of(m1, m2));

        service.freeze(PROJECT_ID, "V3", null);

        verify(noticeSender, times(2)).send(any(), eq(PROJECT_ID), eq("baseline_freeze"), anyString(), anyString(),
                eq("baseline"), eq(BASELINE_ID));
    }

    // ---------- reset：必须挂 approved 变更 ----------

    @Test
    void reset_withoutChangeRejected() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.reset(null, null));
        assertTrue(ex.getMessage().contains("重置基线必须关联变更单"));
        verify(baselineRepository, never()).insert(any(PmBaseline.class));
    }

    @Test
    void reset_changeNotFoundRejected() {
        when(changeRepository.selectById(CHANGE_ID)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.reset(CHANGE_ID, null));
        assertTrue(ex.getMessage().contains("变更单不存在或已被删除"));
    }

    @Test
    void reset_pendingChangeRejected() {
        when(changeRepository.selectById(CHANGE_ID)).thenReturn(change("pending"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.reset(CHANGE_ID, null));
        assertTrue(ex.getMessage().contains("只有已批准的变更单才能用于重置基线"));
        verify(baselineRepository, never()).insert(any(PmBaseline.class));
    }

    @Test
    void reset_rejectedChangeRejected() {
        when(changeRepository.selectById(CHANGE_ID)).thenReturn(change("rejected"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.reset(CHANGE_ID, null));
        assertTrue(ex.getMessage().contains("只有已批准的变更单才能用于重置基线"));
    }

    @Test
    void reset_approvedChangeSnapshotsWithChangeLink() {
        when(changeRepository.selectById(CHANGE_ID)).thenReturn(change("approved"));
        stubSnapshotSources();

        Long id = service.reset(CHANGE_ID, "变更后基线");

        assertEquals(BASELINE_ID, id);
        ArgumentCaptor<PmBaseline> baseline = ArgumentCaptor.forClass(PmBaseline.class);
        verify(baselineRepository).insert(baseline.capture());
        assertEquals(CHANGE_ID, baseline.getValue().getChangeId());
        assertEquals("变更后基线", baseline.getValue().getName());
        assertEquals(3, baseline.getValue().getVersionNo());
        verify(activityRecorder).record(eq(PROJECT_ID), eq("baseline"), eq(BASELINE_ID), eq("reset"), anyList());
    }

    // ---------- compare ----------

    @Test
    void compare_deviationDaysAndDeletedFlag() {
        PmBaseline baseline = new PmBaseline();
        baseline.setId(BASELINE_ID);
        baseline.setProjectId(PROJECT_ID);
        when(baselineRepository.selectById(BASELINE_ID)).thenReturn(baseline);
        PmBaselineItem item1 = new PmBaselineItem();
        item1.setObjectType("task");
        item1.setObjectId(11L);
        item1.setPlannedEnd(BASE_END);
        PmBaselineItem item2 = new PmBaselineItem();
        item2.setObjectType("task");
        item2.setObjectId(12L);
        item2.setPlannedEnd(BASE_END);
        when(baselineItemRepository.selectByBaselineId(BASELINE_ID)).thenReturn(List.of(item1, item2));
        PmTask current = new PmTask();
        current.setId(11L);
        current.setTitle("开发");
        current.setPlannedEnd(BASE_END.plusDays(3));
        when(taskRepository.selectByProjectId(PROJECT_ID)).thenReturn(List.of(current));
        when(milestoneRepository.selectByProjectId(PROJECT_ID)).thenReturn(List.of());

        List<Map<String, Object>> rows = service.compare(BASELINE_ID);

        assertEquals(2, rows.size());
        assertEquals(3L, rows.get(0).get("deviationDays"));
        assertEquals(false, rows.get(0).get("deleted"));
        // 已删对象：标记 deleted，偏差为 null
        assertEquals(true, rows.get(1).get("deleted"));
        assertEquals("（已删除）", rows.get(1).get("name"));
        assertNull(rows.get(1).get("deviationDays"));
    }

    @Test
    void compare_baselineNotFoundRejected() {
        when(baselineRepository.selectById(BASELINE_ID)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.compare(BASELINE_ID));
        assertTrue(ex.getMessage().contains("基线不存在或已被删除"));
    }

    // ---------- delete ----------

    @Test
    void delete_cascadesItemsInSameBatch() {
        PmBaseline baseline = new PmBaseline();
        baseline.setId(BASELINE_ID);
        baseline.setProjectId(PROJECT_ID);
        when(baselineRepository.selectByIds(any())).thenReturn(List.of(baseline));
        PmBaselineItem item = new PmBaselineItem();
        item.setId(1L);
        when(baselineItemRepository.selectIdsByBaselineIds(List.of(BASELINE_ID))).thenReturn(List.of(1L));

        service.delete(List.of(BASELINE_ID));

        verify(baselineItemRepository).deleteByIds(List.of(1L));
        verify(baselineRepository).deleteByIds(List.of(BASELINE_ID));
        verify(activityRecorder).record(eq(PROJECT_ID), eq("baseline"), eq(BASELINE_ID), eq("delete"), any());
    }

    @Test
    void delete_emptySelectionRejected() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.delete(List.of()));
        assertTrue(ex.getMessage().contains("请选择要删除的基线"));
    }
}
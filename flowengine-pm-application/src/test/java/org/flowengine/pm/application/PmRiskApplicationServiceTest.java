package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.entity.PmIssue;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmRisk;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmIssueRepository;
import org.flowengine.pm.domain.repository.PmRiskRepository;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 风险登记册契约测试：
 * ①score/level 一律矩阵计算（入参传值忽略），5×3=15 红、2×4=8 黄，阈值可按项目配置；
 * ②红色风险强制挂应对任务且任务须属于本项目；
 * ③to-issue 双向关联：issue.riskId + risk.issueId/occurred，红→P0 黄→P1，标题截断 100。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmRiskApplicationServiceTest extends PmApplicationTestSupport {

    private static final Long RISK_ID = 600L;
    private static final Long TASK_ID = 500L;
    private static final Long ISSUE_ID = 701L;

    @Mock
    private PmRiskRepository riskRepository;
    @Mock
    private PmIssueRepository issueRepository;
    @Mock
    private PmTaskRepository taskRepository;

    @InjectMocks
    private PmRiskApplicationService service;

    private void stubProject(String configJson) {
        PmProject p = project("active");
        p.setConfigJson(configJson);
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);
    }

    private void stubResponseTask() {
        PmTask task = new PmTask();
        task.setId(TASK_ID);
        task.setProjectId(PROJECT_ID);
        when(taskRepository.selectById(TASK_ID)).thenReturn(task);
    }

    private static PmRisk cmd(int probability, int impact) {
        PmRisk r = new PmRisk();
        r.setProjectId(PROJECT_ID);
        r.setDescription("供应商延期风险");
        r.setProbability(probability);
        r.setImpact(impact);
        return r;
    }

    private PmRisk existing(int probability, int impact, String level) {
        PmRisk r = cmd(probability, impact);
        r.setId(RISK_ID);
        r.setRiskCode("R-1");
        r.setScore(probability * impact);
        r.setLevel(level);
        r.setStatus("open");
        r.setOwnerId(2L);
        r.setOwnerName("张三");
        r.setVersion(1);
        return r;
    }

    // ---------- insert：评分自动 ----------

    @Test
    void insert_scoreComputedByMatrixIgnoringManualInput() {
        stubProject(BASE_CONFIG_JSON);
        stubResponseTask();
        when(riskRepository.selectCount(any())).thenReturn(0L);
        when(riskRepository.insert(any(PmRisk.class))).thenAnswer(inv -> {
            inv.getArgument(0, PmRisk.class).setId(RISK_ID);
            return 1;
        });
        PmRisk entity = cmd(5, 3);
        entity.setResponseTaskId(TASK_ID);
        // 手填评分/等级/issueId 必须被忽略
        entity.setScore(1);
        entity.setLevel("green");
        entity.setIssueId(777L);

        service.insert(entity);

        assertEquals(15, entity.getScore());
        assertEquals("red", entity.getLevel());
        assertEquals("R-1", entity.getRiskCode());
        assertEquals("open", entity.getStatus());
        assertNull(entity.getIssueId(), "issueId 只由 to-issue 回填");
        // 缺省责任人 = 当前登录人
        assertEquals(1L, entity.getOwnerId());
        verify(activityRecorder).record(eq(PROJECT_ID), eq("risk"), eq(RISK_ID), eq("create"), any());
    }

    @Test
    void insert_redWithoutResponseTaskRejected() {
        stubProject(BASE_CONFIG_JSON);
        PmRisk entity = cmd(5, 3);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertTrue(ex.getMessage().contains("红色风险必须指定应对任务"));
        verify(riskRepository, never()).insert(any(PmRisk.class));
    }

    @Test
    void insert_yellowAt8NeedsNoResponseTask() {
        stubProject(BASE_CONFIG_JSON);
        when(riskRepository.selectCount(any())).thenReturn(0L);
        PmRisk entity = cmd(2, 4);

        service.insert(entity);

        assertEquals(8, entity.getScore());
        assertEquals("yellow", entity.getLevel());
    }

    @Test
    void insert_greenBelow8() {
        stubProject(BASE_CONFIG_JSON);
        when(riskRepository.selectCount(any())).thenReturn(0L);
        PmRisk entity = cmd(2, 3);

        service.insert(entity);

        assertEquals(6, entity.getScore());
        assertEquals("green", entity.getLevel());
    }

    @Test
    void insert_customThresholdsFromProjectConfig() {
        // 项目配置 red=10：2×5=10 默认口径是黄，按配置应为红
        stubProject(configWith("\"riskThresholds\":{\"red\":10,\"yellow\":5}"));
        stubResponseTask();
        when(riskRepository.selectCount(any())).thenReturn(0L);
        PmRisk entity = cmd(2, 5);
        entity.setResponseTaskId(TASK_ID);

        service.insert(entity);

        assertEquals(10, entity.getScore());
        assertEquals("red", entity.getLevel());
    }

    @Test
    void insert_missingDescriptionRejected() {
        PmRisk entity = cmd(2, 3);
        entity.setDescription(" ");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertTrue(ex.getMessage().contains("风险描述不能为空"));
    }

    @Test
    void insert_missingProbabilityRejected() {
        stubProject(BASE_CONFIG_JSON);
        PmRisk entity = cmd(2, 3);
        entity.setProbability(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertTrue(ex.getMessage().contains("概率与影响不能为空"));
    }

    @Test
    void insert_probabilityOutOfRangeRejected() {
        stubProject(BASE_CONFIG_JSON);
        PmRisk entity = cmd(6, 3);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertTrue(ex.getMessage().contains("概率与影响取值范围为 1–5"));
    }

    @Test
    void insert_responseTaskFromOtherProjectRejected() {
        stubProject(BASE_CONFIG_JSON);
        PmTask other = new PmTask();
        other.setId(TASK_ID);
        other.setProjectId(999L);
        when(taskRepository.selectById(TASK_ID)).thenReturn(other);
        PmRisk entity = cmd(5, 3);
        entity.setResponseTaskId(TASK_ID);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertTrue(ex.getMessage().contains("应对任务不存在或不属于本项目"));
    }

    @Test
    void insert_invalidStatusRejected() {
        stubProject(BASE_CONFIG_JSON);
        PmRisk entity = cmd(2, 3);
        entity.setStatus("done");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertTrue(ex.getMessage().contains("风险状态只能是 open/closed/occurred"));
    }

    @Test
    void insert_assignToOtherSendsNotice() {
        stubProject(BASE_CONFIG_JSON);
        when(riskRepository.selectCount(any())).thenReturn(0L);
        when(riskRepository.insert(any(PmRisk.class))).thenAnswer(inv -> {
            inv.getArgument(0, PmRisk.class).setId(RISK_ID);
            return 1;
        });
        PmRisk entity = cmd(2, 3);
        entity.setOwnerId(2L);

        service.insert(entity);

        verify(noticeSender).send(eq(2L), eq(PROJECT_ID), eq("risk_assign"), anyString(), anyString(),
                eq("risk"), eq(RISK_ID));
    }

    // ---------- update：重算评分 ----------

    @Test
    void update_recalculatesScoreIgnoringManualInput() {
        stubProject(BASE_CONFIG_JSON);
        stubResponseTask();
        when(riskRepository.selectById(RISK_ID)).thenReturn(existing(2, 2, "green"));
        when(riskRepository.updateWithVersion(any(), eq(1))).thenReturn(1);
        PmRisk entity = new PmRisk();
        entity.setId(RISK_ID);
        entity.setProbability(5);
        entity.setImpact(3);
        entity.setResponseTaskId(TASK_ID);
        entity.setScore(1);
        entity.setLevel("green");
        entity.setVersion(1);

        Integer next = service.update(entity);

        assertEquals(2, next);
        ArgumentCaptor<PmRisk> patch = ArgumentCaptor.forClass(PmRisk.class);
        verify(riskRepository).updateWithVersion(patch.capture(), eq(1));
        assertEquals(15, patch.getValue().getScore());
        assertEquals("red", patch.getValue().getLevel());
    }

    @Test
    void update_redUsesExistingResponseTaskWhenNotPassed() {
        stubProject(BASE_CONFIG_JSON);
        PmRisk existing = existing(2, 2, "green");
        existing.setResponseTaskId(TASK_ID);
        when(riskRepository.selectById(RISK_ID)).thenReturn(existing);
        when(riskRepository.updateWithVersion(any(), eq(1))).thenReturn(1);
        PmRisk entity = new PmRisk();
        entity.setId(RISK_ID);
        entity.setProbability(5);
        entity.setImpact(3);
        entity.setVersion(1);

        service.update(entity);

        ArgumentCaptor<PmRisk> patch = ArgumentCaptor.forClass(PmRisk.class);
        verify(riskRepository).updateWithVersion(patch.capture(), eq(1));
        assertEquals("red", patch.getValue().getLevel());
    }

    @Test
    void update_redWithoutAnyResponseTaskRejected() {
        stubProject(BASE_CONFIG_JSON);
        when(riskRepository.selectById(RISK_ID)).thenReturn(existing(2, 2, "green"));
        PmRisk entity = new PmRisk();
        entity.setId(RISK_ID);
        entity.setProbability(5);
        entity.setImpact(3);
        entity.setVersion(1);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(entity));
        assertTrue(ex.getMessage().contains("红色风险必须指定应对任务"));
    }

    @Test
    void update_versionConflictReturns409() {
        stubProject(BASE_CONFIG_JSON);
        when(riskRepository.selectById(RISK_ID)).thenReturn(existing(2, 2, "green"));
        when(riskRepository.updateWithVersion(any(), eq(1))).thenReturn(0);
        PmRisk entity = new PmRisk();
        entity.setId(RISK_ID);
        entity.setVersion(1);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(entity));
        assertEquals(409, ex.getCode());
        assertTrue(ex.getMessage().contains("风险已被其他人修改"));
    }

    // ---------- toIssue：双向关联 ----------

    @Test
    void toIssue_linksBothSidesAndTruncatesTitle() {
        PmRisk risk = existing(5, 3, "red");
        risk.setDescription("长".repeat(150));
        when(riskRepository.selectById(RISK_ID)).thenReturn(risk);
        when(issueRepository.selectCount(any())).thenReturn(0L);
        when(issueRepository.insert(any(PmIssue.class))).thenAnswer(inv -> {
            inv.getArgument(0, PmIssue.class).setId(ISSUE_ID);
            return 1;
        });
        when(riskRepository.updateWithVersion(any(), eq(1))).thenReturn(1);

        Long issueId = service.toIssue(RISK_ID);

        assertEquals(ISSUE_ID, issueId);
        ArgumentCaptor<PmIssue> issue = ArgumentCaptor.forClass(PmIssue.class);
        verify(issueRepository).insert(issue.capture());
        assertEquals(100, issue.getValue().getTitle().length());
        assertEquals("P0", issue.getValue().getPriority());
        assertEquals("I-1", issue.getValue().getIssueCode());
        assertEquals(RISK_ID, issue.getValue().getRiskId());
        assertEquals("open", issue.getValue().getStatus());
        assertEquals(2L, issue.getValue().getOwnerId());
        ArgumentCaptor<PmRisk> patch = ArgumentCaptor.forClass(PmRisk.class);
        verify(riskRepository).updateWithVersion(patch.capture(), eq(1));
        assertEquals("occurred", patch.getValue().getStatus());
        assertEquals(ISSUE_ID, patch.getValue().getIssueId());
        verify(noticeSender).send(eq(2L), eq(PROJECT_ID), eq("risk_to_issue"), anyString(), anyString(),
                eq("issue"), eq(ISSUE_ID));
    }

    @Test
    void toIssue_yellowMapsToP1() {
        PmRisk risk = existing(2, 4, "yellow");
        when(riskRepository.selectById(RISK_ID)).thenReturn(risk);
        when(issueRepository.selectCount(any())).thenReturn(0L);
        when(issueRepository.insert(any(PmIssue.class))).thenAnswer(inv -> {
            inv.getArgument(0, PmIssue.class).setId(ISSUE_ID);
            return 1;
        });
        when(riskRepository.updateWithVersion(any(), eq(1))).thenReturn(1);

        service.toIssue(RISK_ID);

        ArgumentCaptor<PmIssue> issue = ArgumentCaptor.forClass(PmIssue.class);
        verify(issueRepository).insert(issue.capture());
        assertEquals("P1", issue.getValue().getPriority());
    }

    @Test
    void toIssue_duplicateRejected() {
        PmRisk risk = existing(5, 3, "red");
        risk.setIssueId(777L);
        when(riskRepository.selectById(RISK_ID)).thenReturn(risk);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.toIssue(RISK_ID));
        assertTrue(ex.getMessage().contains("请勿重复操作"));
        verify(issueRepository, never()).insert(any(PmIssue.class));
    }

    @Test
    void toIssue_versionConflictReturns409() {
        when(riskRepository.selectById(RISK_ID)).thenReturn(existing(2, 3, "green"));
        when(issueRepository.selectCount(any())).thenReturn(0L);
        when(issueRepository.insert(any(PmIssue.class))).thenAnswer(inv -> {
            inv.getArgument(0, PmIssue.class).setId(ISSUE_ID);
            return 1;
        });
        when(riskRepository.updateWithVersion(any(), eq(1))).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.toIssue(RISK_ID));
        assertEquals(409, ex.getCode());
        assertTrue(ex.getMessage().contains("风险已被其他人修改"));
    }
}
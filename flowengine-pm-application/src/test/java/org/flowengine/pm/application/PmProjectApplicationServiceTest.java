package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmProjectType;
import org.flowengine.pm.domain.model.entity.PmStage;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.flowengine.pm.domain.repository.PmProjectTypeRepository;
import org.flowengine.pm.domain.repository.PmStageRepository;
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
import java.time.Year;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 项目/立项应用服务契约测试：
 * ①create 编号结构化（类型码-年份-流水）+ 模板整块拷贝锁版本 + owner 成员落库；
 * ②submitReview 必填门禁前移（缺目标/预算等拒绝提交）；
 * ③review 状态机 approved/rejected/hold，approved 实例化阶段模板；
 * ④乐观锁命中 0 行 → 409 语义。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmProjectApplicationServiceTest extends PmApplicationTestSupport {

    private static final String STAGES_CONFIG = configWith(
            "\"stages\":[{\"name\":\"启动\",\"checklist\":[\"立项书\"]},{\"name\":\"收尾\"}]");

    @Mock
    private PmProjectRepository projectRepository;
    @Mock
    private PmProjectTypeRepository typeRepository;
    @Mock
    private PmMemberRepository memberRepository;
    @Mock
    private PmStageRepository stageRepository;

    @InjectMocks
    private PmProjectApplicationService service;

    /** 必填项齐全的草稿 */
    private static PmProject fullDraft() {
        PmProject p = project("draft");
        p.setTypeId(10L);
        p.setSponsorId(2L);
        p.setManagerId(1L);
        p.setObjectives("提升交付效率");
        p.setPlannedStart(LocalDate.now());
        p.setPlannedEnd(LocalDate.now().plusDays(30));
        p.setBudgetTotal(new BigDecimal("100000"));
        p.setVersion(2);
        return p;
    }

    private PmProjectType type() {
        PmProjectType t = new PmProjectType();
        t.setId(10L);
        t.setTypeCode("SW");
        t.setVersion(3);
        t.setConfigJson(BASE_CONFIG_JSON);
        return t;
    }

    // ---------- create ----------

    @Test
    void create_generatesStructuredCodeAndCopiesTemplate() {
        PmProjectType type = type();
        when(typeRepository.selectById(10L)).thenReturn(type);
        String year = String.valueOf(Year.now().getValue());
        // 历史最大值：编号流水 2、项目键流水 5（含已删项目，删除不回收单号）
        PmProject old = new PmProject();
        old.setProjectCode("SW-" + year + "-0002");
        old.setProjectKey("SW5");
        when(projectRepository.selectByCodePrefixIncludeDeleted("SW")).thenReturn(java.util.List.of(old));
        when(projectRepository.insert(any(PmProject.class))).thenAnswer(inv -> {
            inv.getArgument(0, PmProject.class).setId(PROJECT_ID);
            return 1;
        });
        PmProject cmd = new PmProject();
        cmd.setName("新项目");
        cmd.setTypeId(10L);

        Long id = service.create(cmd);

        assertEquals(PROJECT_ID, id);
        assertEquals("SW-" + year + "-0003", cmd.getProjectCode());
        assertEquals("SW6", cmd.getProjectKey());
        assertEquals("SW", cmd.getTypeCode());
        // 模板整块拷贝 + 锁定模板版本
        assertEquals(BASE_CONFIG_JSON, cmd.getConfigJson());
        assertEquals(3, cmd.getTemplateVersion());
        assertEquals("draft", cmd.getStatus());
        // 缺省负责人/发起人 = 当前登录人
        assertEquals(1L, cmd.getManagerId());
        assertEquals("管理员", cmd.getManagerName());
        assertEquals(1L, cmd.getSponsorId());
        assertEquals("private", cmd.getVisibility());
        assertEquals("P2", cmd.getPriority());
        assertEquals("green", cmd.getHealth());
        assertEquals(0, cmd.getVersion());
        assertEquals("000000", cmd.getTenantId());
        verify(activityRecorder).record(eq(PROJECT_ID), eq("project"), eq(PROJECT_ID), eq("create"), isNull());
    }

    @Test
    void create_insertsOwnerMember() {
        when(typeRepository.selectById(10L)).thenReturn(type());
        when(projectRepository.selectByCodePrefixIncludeDeleted("SW")).thenReturn(java.util.List.of());
        when(projectRepository.insert(any(PmProject.class))).thenAnswer(inv -> {
            inv.getArgument(0, PmProject.class).setId(PROJECT_ID);
            return 1;
        });
        PmProject cmd = new PmProject();
        cmd.setName("新项目");
        cmd.setTypeId(10L);

        service.create(cmd);

        ArgumentCaptor<PmMember> captor = ArgumentCaptor.forClass(PmMember.class);
        verify(memberRepository).insert(captor.capture());
        PmMember owner = captor.getValue();
        assertEquals(PROJECT_ID, owner.getProjectId());
        assertEquals(1L, owner.getUserId());
        assertEquals("owner", owner.getRoleCode());
        assertEquals(100, owner.getAllocation());
    }

    @Test
    void create_missingNameRejected() {
        PmProject cmd = new PmProject();
        cmd.setTypeId(10L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(cmd));
        assertTrue(ex.getMessage().contains("项目名称不能为空"));
    }

    @Test
    void create_missingTypeRejected() {
        PmProject cmd = new PmProject();
        cmd.setName("新项目");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(cmd));
        assertTrue(ex.getMessage().contains("请选择项目类型"));
    }

    @Test
    void create_typeNotFoundRejected() {
        when(typeRepository.selectById(10L)).thenReturn(null);
        PmProject cmd = new PmProject();
        cmd.setName("新项目");
        cmd.setTypeId(10L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(cmd));
        assertTrue(ex.getMessage().contains("项目类型不存在"));
    }

    // ---------- submitReview 必填门禁 ----------

    @Test
    void submitReview_missingObjectivesRejected() {
        PmProject p = fullDraft();
        p.setObjectives(null);
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submitReview(PROJECT_ID));
        assertTrue(ex.getMessage().contains("目标"), "缺 objectives 的消息应含「目标」，实际：" + ex.getMessage());
        assertTrue(ex.getMessage().contains("提交评审前必须填写"));
        verify(projectRepository, never()).updateWithVersion(any(), anyInt());
    }

    @Test
    void submitReview_aggregatesAllMissingFields() {
        PmProject p = project("draft");
        p.setName(null);
        p.setManagerId(null);
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submitReview(PROJECT_ID));
        String msg = ex.getMessage();
        assertTrue(msg.contains("项目名称"));
        assertTrue(msg.contains("项目类型"));
        assertTrue(msg.contains("发起人"));
        assertTrue(msg.contains("拟任负责人"));
        assertTrue(msg.contains("目标"));
        assertTrue(msg.contains("计划起止日期"));
        assertTrue(msg.contains("概算预算"));
    }

    @Test
    void submitReview_zeroBudgetRejected() {
        PmProject p = fullDraft();
        p.setBudgetTotal(BigDecimal.ZERO);
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submitReview(PROJECT_ID));
        assertTrue(ex.getMessage().contains("概算预算"));
    }

    @Test
    void submitReview_wrongStatusRejected() {
        PmProject p = fullDraft();
        p.setStatus("active");
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submitReview(PROJECT_ID));
        assertTrue(ex.getMessage().contains("只有草稿或已驳回状态可提交评审"));
    }

    @Test
    void submitReview_endBeforeStartRejected() {
        PmProject p = fullDraft();
        p.setPlannedEnd(p.getPlannedStart().minusDays(1));
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submitReview(PROJECT_ID));
        assertTrue(ex.getMessage().contains("计划结束日期不能早于开始日期"));
    }

    @Test
    void submitReview_happyFromRejectedNotifiesSponsor() {
        PmProject p = fullDraft();
        p.setStatus("rejected");
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);
        when(projectRepository.updateWithVersion(any(), eq(2))).thenReturn(1);

        service.submitReview(PROJECT_ID);

        ArgumentCaptor<PmProject> captor = ArgumentCaptor.forClass(PmProject.class);
        verify(projectRepository).updateWithVersion(captor.capture(), eq(2));
        assertEquals("pending_review", captor.getValue().getStatus());
        verify(noticeSender).send(eq(2L), eq(PROJECT_ID), eq("project_review"), anyString(), anyString(),
                eq("project"), eq(PROJECT_ID));
    }

    /**
     * 契约：updateWithVersion 命中 0 行即版本冲突，应抛 409 语义异常。
     * 生产代码 submitReview 忽略返回值（冲突时静默无操作还发通知）——本用例按契约断言，允许失败暴露 bug。
     */
    @Test
    void submitReview_versionConflictShouldThrow409() {
        PmProject p = fullDraft();
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);
        when(projectRepository.updateWithVersion(any(), eq(2))).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.submitReview(PROJECT_ID));
        assertEquals(409, ex.getCode());
        assertTrue(ex.getMessage().contains("已被其他人修改"));
    }

    // ---------- review 状态机 ----------

    @Test
    void review_approvedInstantiatesStagesFromConfig() {
        PmProject p = fullDraft();
        p.setStatus("pending_review");
        p.setConfigJson(STAGES_CONFIG);
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);
        when(projectRepository.updateWithVersion(any(), anyInt())).thenReturn(1);

        service.review(PROJECT_ID, "approved", null);

        ArgumentCaptor<PmProject> captor = ArgumentCaptor.forClass(PmProject.class);
        verify(projectRepository).updateWithVersion(captor.capture(), eq(2));
        assertEquals("approved", captor.getValue().getStatus());
        ArgumentCaptor<PmStage> stages = ArgumentCaptor.forClass(PmStage.class);
        verify(stageRepository, times(2)).insert(stages.capture());
        assertEquals("启动", stages.getAllValues().get(0).getName());
        assertEquals(1, stages.getAllValues().get(0).getSortNo());
        assertEquals("pending", stages.getAllValues().get(0).getStatus());
        assertTrue(stages.getAllValues().get(0).getGateChecklistJson().contains("立项书"));
        assertEquals("收尾", stages.getAllValues().get(1).getName());
        assertEquals(2, stages.getAllValues().get(1).getSortNo());
        verify(noticeSender).send(eq(1L), eq(PROJECT_ID), eq("project_review_result"), anyString(), anyString(),
                eq("project"), eq(PROJECT_ID));
    }

    @Test
    void review_rejectedRequiresNote() {
        PmProject p = fullDraft();
        p.setStatus("pending_review");
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.review(PROJECT_ID, "rejected", " "));
        assertTrue(ex.getMessage().contains("驳回必须填写意见"));
        verify(projectRepository, never()).updateWithVersion(any(), anyInt());
    }

    @Test
    void review_invalidResultRejected() {
        PmProject p = fullDraft();
        p.setStatus("pending_review");
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.review(PROJECT_ID, "maybe", null));
        assertTrue(ex.getMessage().contains("评审结论只能是 approved/rejected/hold"));
    }

    @Test
    void review_wrongStatusRejected() {
        PmProject p = fullDraft();
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.review(PROJECT_ID, "approved", null));
        assertTrue(ex.getMessage().contains("当前状态不可评审"));
    }

    @Test
    void review_holdKeepsReviewingWithoutStages() {
        PmProject p = fullDraft();
        p.setStatus("pending_review");
        p.setConfigJson(STAGES_CONFIG);
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);
        when(projectRepository.updateWithVersion(any(), anyInt())).thenReturn(1);

        service.review(PROJECT_ID, "hold", "材料待补");

        ArgumentCaptor<PmProject> captor = ArgumentCaptor.forClass(PmProject.class);
        verify(projectRepository).updateWithVersion(captor.capture(), eq(2));
        assertEquals("reviewing", captor.getValue().getStatus());
        verify(stageRepository, never()).insert(any());
    }

    // ---------- start / update ----------

    @Test
    void start_requiresApproved() {
        when(permission.requireProject(PROJECT_ID)).thenReturn(project("draft"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.start(PROJECT_ID));
        assertTrue(ex.getMessage().contains("只有已立项项目可启动"));
    }

    @Test
    void start_happySetsActiveAndActualStart() {
        PmProject p = project("approved");
        p.setVersion(4);
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);
        when(projectRepository.updateWithVersion(any(), eq(4))).thenReturn(1);

        service.start(PROJECT_ID);

        ArgumentCaptor<PmProject> captor = ArgumentCaptor.forClass(PmProject.class);
        verify(projectRepository).updateWithVersion(captor.capture(), eq(4));
        assertEquals("active", captor.getValue().getStatus());
        assertEquals(LocalDate.now(), captor.getValue().getActualStart());
    }

    @Test
    void update_versionConflictReturns409() {
        PmProject existing = project("active");
        existing.setVersion(2);
        when(permission.requireProject(PROJECT_ID)).thenReturn(existing);
        when(projectRepository.updateWithVersion(any(), eq(2))).thenReturn(0);
        PmProject cmd = new PmProject();
        cmd.setId(PROJECT_ID);
        cmd.setName("改名");
        cmd.setVersion(2);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertEquals(409, ex.getCode());
        assertTrue(ex.getMessage().contains("已被其他人修改"));
        verify(activityRecorder, never()).record(any(), anyString(), any(), eq("update"), any());
    }

    // ---------- cancel / archive 状态守卫（行为锁定：纯规则搬实体前先锁当前行为） ----------

    @Test
    void 取消_草稿可取消() {
        PmProject p = project("draft");
        p.setVersion(2);
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);
        when(projectRepository.updateWithVersion(any(), eq(2))).thenReturn(1);

        service.cancel(PROJECT_ID);

        ArgumentCaptor<PmProject> captor = ArgumentCaptor.forClass(PmProject.class);
        verify(projectRepository).updateWithVersion(captor.capture(), eq(2));
        assertEquals("cancelled", captor.getValue().getStatus());
    }

    @Test
    void 取消_进行中拒绝() {
        when(permission.requireProject(PROJECT_ID)).thenReturn(project("active"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.cancel(PROJECT_ID));
        assertTrue(ex.getMessage().contains("只有草稿或待评审项目可取消"));
        verify(projectRepository, never()).updateWithVersion(any(), anyInt());
    }

    @Test
    void 归档_进行中可归档并记实际结束() {
        PmProject p = project("active");
        p.setVersion(2);
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);
        when(projectRepository.updateWithVersion(any(), eq(2))).thenReturn(1);

        service.archive(PROJECT_ID, false);

        ArgumentCaptor<PmProject> captor = ArgumentCaptor.forClass(PmProject.class);
        verify(projectRepository).updateWithVersion(captor.capture(), eq(2));
        assertEquals("archived", captor.getValue().getStatus());
        assertEquals(LocalDate.now(), captor.getValue().getActualEnd());
    }

    @Test
    void 归档_草稿拒绝() {
        when(permission.requireProject(PROJECT_ID)).thenReturn(project("draft"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.archive(PROJECT_ID, false));
        assertTrue(ex.getMessage().contains("只有进行中项目可归档"));
    }

    @Test
    void 取消归档_已归档可还原且不写实际结束() {
        PmProject p = project("archived");
        p.setVersion(2);
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);
        when(projectRepository.updateWithVersion(any(), eq(2))).thenReturn(1);

        service.archive(PROJECT_ID, true);

        ArgumentCaptor<PmProject> captor = ArgumentCaptor.forClass(PmProject.class);
        verify(projectRepository).updateWithVersion(captor.capture(), eq(2));
        assertEquals("active", captor.getValue().getStatus());
        assertNull(captor.getValue().getActualEnd());
    }

    @Test
    void 取消归档_未归档拒绝() {
        when(permission.requireProject(PROJECT_ID)).thenReturn(project("active"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.archive(PROJECT_ID, true));
        assertTrue(ex.getMessage().contains("只有已归档项目可取消归档"));
    }

    @Test
    void update_happyReturnsNextVersion() {
        PmProject existing = project("active");
        existing.setVersion(2);
        when(permission.requireProject(PROJECT_ID)).thenReturn(existing);
        when(projectRepository.updateWithVersion(any(), eq(2))).thenReturn(1);
        PmProject cmd = new PmProject();
        cmd.setId(PROJECT_ID);
        cmd.setName("改名");
        cmd.setVersion(2);

        Integer next = service.update(cmd);

        assertEquals(3, next);
        verify(activityRecorder).record(eq(PROJECT_ID), eq("project"), eq(PROJECT_ID), eq("update"), any());
    }
}
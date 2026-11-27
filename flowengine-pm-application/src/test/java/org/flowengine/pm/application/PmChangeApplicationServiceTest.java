package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.entity.PmChange;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.repository.PmChangeRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.flowengine.pm.application.support.PmBizSeqAllocator;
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
import java.time.LocalDateTime;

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
 * 变更请求契约测试：
 * ①影响分析五项（scope/days/cost/resource/risk）创建必填，缺任一拒绝进入决议流程；
 * ②决议 pending → approved/rejected/deferred，非 approved 必须填说明；
 * ③approved 通知项目经理可重设基线 + 回执提出人；④乐观锁 0 行 → 409。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmChangeApplicationServiceTest extends PmApplicationTestSupport {

    private static final Long CHANGE_ID = 800L;

    @Mock
    private PmChangeRepository changeRepository;
    @Mock
    private PmTaskRepository taskRepository;
    @Mock
    private PmBizSeqAllocator bizSeq;

    @InjectMocks
    private PmChangeApplicationService service;

    @org.junit.jupiter.api.BeforeEach
    void stubCodes() {
        when(bizSeq.nextCode(PROJECT_ID, PmBizSeqAllocator.Kind.CHANGE)).thenReturn("C-001");
    }

    /** 五项影响评估齐全的变更 */
    private static PmChange fullCmd() {
        PmChange c = new PmChange();
        c.setProjectId(PROJECT_ID);
        c.setTitle("增加报表导出");
        c.setImpactScope("报表模块");
        c.setImpactDays(5);
        c.setImpactCost(new BigDecimal("20000"));
        c.setImpactResource("后端 1 人");
        c.setImpactRisk("交付延期风险低");
        return c;
    }

    private PmChange existing(String status) {
        PmChange c = fullCmd();
        c.setId(CHANGE_ID);
        c.setChangeCode("C-1");
        c.setStatus(status);
        c.setVersion(1);
        c.setCreateBy("2");
        return c;
    }

    private void stubProjectManager(Long managerId) {
        PmProject p = project("active");
        p.setManagerId(managerId);
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);
    }

    // ---------- insert：五项必填 ----------

    @Test
    void insert_happyPendingWithCodeAndManagerNotice() {
        stubProjectManager(1L);
        when(changeRepository.insert(any(PmChange.class))).thenAnswer(inv -> {
            inv.getArgument(0, PmChange.class).setId(CHANGE_ID);
            return 1;
        });
        PmChange entity = fullCmd();
        // 决议字段只由 decide 写入，入参预置必须被清空
        entity.setDecidedId(9L);
        entity.setBaselineId(8L);

        Long id = service.insert(entity);

        assertEquals(CHANGE_ID, id);
        assertEquals("C-001", entity.getChangeCode());
        assertEquals("pending", entity.getStatus());
        assertNull(entity.getDecidedId());
        assertNull(entity.getBaselineId());
        assertNull(entity.getDecidedAt());
        verify(noticeSender).send(eq(1L), eq(PROJECT_ID), eq("change_submit"), anyString(), anyString(),
                eq("change"), eq(CHANGE_ID));
    }

    @Test
    void insert_missingImpactScopeRejected() {
        PmChange entity = fullCmd();
        entity.setImpactScope(" ");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertTrue(ex.getMessage().contains("impactScope"));
    }

    @Test
    void insert_missingImpactDaysRejected() {
        PmChange entity = fullCmd();
        entity.setImpactDays(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertTrue(ex.getMessage().contains("impactDays"));
        verify(changeRepository, never()).insert(any(PmChange.class));
    }

    @Test
    void insert_missingImpactCostRejected() {
        PmChange entity = fullCmd();
        entity.setImpactCost(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertTrue(ex.getMessage().contains("impactCost"));
    }

    @Test
    void insert_missingImpactResourceRejected() {
        PmChange entity = fullCmd();
        entity.setImpactResource(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertTrue(ex.getMessage().contains("impactResource"));
    }

    @Test
    void insert_missingImpactRiskRejected() {
        PmChange entity = fullCmd();
        entity.setImpactRisk("");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertTrue(ex.getMessage().contains("impactRisk"));
    }

    @Test
    void insert_missingTitleRejected() {
        PmChange entity = fullCmd();
        entity.setTitle(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertTrue(ex.getMessage().contains("变更标题不能为空"));
    }

    // ---------- update ----------

    @Test
    void update_onlyPendingEditable() {
        when(changeRepository.selectById(CHANGE_ID)).thenReturn(existing("approved"));
        PmChange entity = new PmChange();
        entity.setId(CHANGE_ID);
        entity.setTitle("改名");
        entity.setVersion(1);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(entity));
        assertTrue(ex.getMessage().contains("只有待决议的变更可修改"));
    }

    @Test
    void update_blankImpactScopeRejected() {
        when(changeRepository.selectById(CHANGE_ID)).thenReturn(existing("pending"));
        PmChange entity = new PmChange();
        entity.setId(CHANGE_ID);
        entity.setImpactScope(" ");
        entity.setVersion(1);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(entity));
        assertTrue(ex.getMessage().contains("影响范围不能置空"));
    }

    @Test
    void update_versionConflictReturns409() {
        when(changeRepository.selectById(CHANGE_ID)).thenReturn(existing("pending"));
        when(changeRepository.updateWithVersion(any(), eq(1))).thenReturn(0);
        PmChange entity = new PmChange();
        entity.setId(CHANGE_ID);
        entity.setTitle("改名");
        entity.setVersion(1);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(entity));
        assertEquals(409, ex.getCode());
        assertTrue(ex.getMessage().contains("变更已被其他人修改"));
    }

    // ---------- decide ----------

    @Test
    void decide_approvedNotifiesManagerAndRequester() {
        when(changeRepository.selectById(CHANGE_ID)).thenReturn(existing("pending"));
        when(changeRepository.updateWithVersion(any(), eq(1))).thenReturn(1);
        stubProjectManager(1L);

        service.decide(CHANGE_ID, "approved", null);

        ArgumentCaptor<PmChange> patch = ArgumentCaptor.forClass(PmChange.class);
        verify(changeRepository).updateWithVersion(patch.capture(), eq(1));
        assertEquals("approved", patch.getValue().getStatus());
        assertEquals(1L, patch.getValue().getDecidedId());
        assertEquals("管理员", patch.getValue().getDecidedName());
        // 项目经理收「可重设基线」，提出人（createBy=2）收决议回执
        verify(noticeSender).send(eq(1L), eq(PROJECT_ID), eq("change_approved"), anyString(), anyString(),
                eq("change"), eq(CHANGE_ID));
        verify(noticeSender).send(eq(2L), eq(PROJECT_ID), eq("change_decided"), anyString(), anyString(),
                eq("change"), eq(CHANGE_ID));
    }

    @Test
    void decide_rejectedWithoutNoteRejected() {
        when(changeRepository.selectById(CHANGE_ID)).thenReturn(existing("pending"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.decide(CHANGE_ID, "rejected", null));
        assertTrue(ex.getMessage().contains("驳回或暂缓必须填写决议说明"));
        verify(changeRepository, never()).updateWithVersion(any(), anyInt());
    }

    @Test
    void decide_deferredWithoutNoteRejected() {
        when(changeRepository.selectById(CHANGE_ID)).thenReturn(existing("pending"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.decide(CHANGE_ID, "deferred", " "));
        assertTrue(ex.getMessage().contains("驳回或暂缓必须填写决议说明"));
    }

    @Test
    void decide_deferredWithNoteSucceedsWithoutBaselineNotice() {
        when(changeRepository.selectById(CHANGE_ID)).thenReturn(existing("pending"));
        when(changeRepository.updateWithVersion(any(), eq(1))).thenReturn(1);
        stubProjectManager(1L);

        service.decide(CHANGE_ID, "deferred", "下季度再议");

        ArgumentCaptor<PmChange> patch = ArgumentCaptor.forClass(PmChange.class);
        verify(changeRepository).updateWithVersion(patch.capture(), eq(1));
        assertEquals("deferred", patch.getValue().getStatus());
        assertEquals("下季度再议", patch.getValue().getDecisionNote());
        verify(noticeSender, never()).send(any(), any(), eq("change_approved"), anyString(), anyString(),
                anyString(), any());
    }

    @Test
    void decide_invalidResultRejected() {
        when(changeRepository.selectById(CHANGE_ID)).thenReturn(existing("pending"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.decide(CHANGE_ID, "ok", null));
        assertTrue(ex.getMessage().contains("决议结论只能是 approved/rejected/deferred"));
    }

    @Test
    void decide_notPendingRejected() {
        when(changeRepository.selectById(CHANGE_ID)).thenReturn(existing("approved"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.decide(CHANGE_ID, "approved", null));
        assertTrue(ex.getMessage().contains("只有待决议的变更可决议"));
    }

    @Test
    void decide_versionConflictReturns409() {
        when(changeRepository.selectById(CHANGE_ID)).thenReturn(existing("pending"));
        when(changeRepository.updateWithVersion(any(), eq(1))).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.decide(CHANGE_ID, "approved", null));
        assertEquals(409, ex.getCode());
        assertTrue(ex.getMessage().contains("变更已被其他人修改"));
    }
}
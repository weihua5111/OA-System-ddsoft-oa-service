package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysD8ExamGovernance;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD8ExamGovernanceMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D8-04-01 考试治理：AI 建议不发布、人工复核分差、作弊冻结与分数范围。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D8ExamActionServiceTest {

    @Mock SysD8ExamGovernanceMapper mapper;
    @Mock SysEventOutboxMapper outboxMapper;

    private D8ExamActionService service() {
        return new D8ExamActionService(mapper, new D8ActionSupport(outboxMapper, new ObjectMapper()));
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    @Test
    void aiGradeShouldStaySuggestionOnly() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("exam:take:answer"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().aiGrade(1L, 2L, new BigDecimal("88.50"), "req-grade");
            assertEquals("AI_GRADED", out.get("status"));
            assertEquals(new BigDecimal("88.50"), out.get("aiScore"));
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D8ExamAiGraded", ev.getValue().getEventType());
        }
    }

    @Test
    void humanReviewShouldPublishWithDelta() {
        SysD8ExamGovernance aiRow = new SysD8ExamGovernance();
        aiRow.setId(3L);
        aiRow.setTenantId("000000");
        aiRow.setAnswerSheetId(2L);
        aiRow.setStatus("AI_GRADED");
        aiRow.setAiScore(new BigDecimal("88.50"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("exam:manage:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectOne(any())).thenReturn(null, null, null, aiRow);
            Map<String, Object> out = service().reviewScore(1L, 2L, new BigDecimal("90.00"), true, "req-review");
            assertEquals("PUBLISHED", out.get("status"));
            assertEquals(new BigDecimal("1.50"), out.get("scoreDelta"));
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D8ExamScorePublished", ev.getValue().getEventType());
        }
    }

    @Test
    void flaggedSheetShouldBlockReview() {
        SysD8ExamGovernance flagged = new SysD8ExamGovernance();
        flagged.setId(4L);
        flagged.setStatus("FLAGGED");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("exam:manage:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectOne(any())).thenReturn(null, flagged);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().reviewScore(1L, 2L, new BigDecimal("90"), true, "req-flag-review"));
            assertTrue(ex.getMessage().contains("D8_EXAM_SHEET_FLAGGED"));
            verify(mapper, never()).insert(any(SysD8ExamGovernance.class));
        }
    }

    @Test
    void scoreOutOfRangeShouldBeRejected() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("exam:take:answer"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().aiGrade(1L, 2L, new BigDecimal("120"), "req-bad"));
            assertTrue(ex.getMessage().contains("D8_EXAM_SCORE_INVALID"));
            verify(mapper, never()).insert(any(SysD8ExamGovernance.class));
        }
    }
}

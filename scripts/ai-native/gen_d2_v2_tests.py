"""D2 真双轨返工单元测试生成器（v2）。

每个任务生成 6 个行为不变量测试，覆盖真实架构防线：
  1) 权限拒绝（D2_FORBIDDEN，无委派、无投影写入）
  2) 幂等重放（命中投影，不重复委派）
  3) 输入安全闸门（拒绝不安全参数，无委派）
  4) 委派未装配时显式失败（D2_DELEGATE_NOT_WIRED，禁止静默直写）
  5) 正常委派 + 投影 + Outbox 事件（业务状态由既有领域服务产出）
  6) 租户范围投影查询
"""
from __future__ import annotations
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TEST = ROOT / "flowengine-modules/flowengine-system/src/test/java/org/flowengine/system/service/impl"

# cap -> (method, signature, valid_args, invalid_args, guard_error_code, extra_assert)
CASES = {
    "Workbench": dict(
        m="applyAiView", sig="String viewMode, String cardsJson, String requestKey",
        valid='"CLASSIC", "[\\"backlog\\",\\"calendar\\"]", "rk1"',
        invalid='"CLASSIC", "not-json", "rk1"',
        guard="D2_WORKBENCH_CARDS_INVALID",
    ),
    "CollabTaskLifecycle": dict(
        m="createTask", sig="String title, String description, String requestKey",
        valid='"任务标题", "任务描述", "rk1"',
        invalid='"", "", "rk1"',
        guard="D2_TASK_TITLE_REQUIRED",
    ),
    "PersonalSpace": dict(
        m="summary", sig="String requestKey",
        valid='"rk1"',
        invalid='"rk1"',
        guard=None,  # 个人事项无输入闸门，改为断言不接收外部用户ID
    ),
    "Schedule": dict(
        m="createSchedule", sig="String title, String startAt, String endAt, String requestKey",
        valid='"站会", "2027-01-01T09:00:00", "2027-01-01T10:00:00", "rk1"',
        invalid='"", "2027-01-01T09:00:00", "2027-01-01T10:00:00", "rk1"',
        guard="D2_SCHEDULE_TITLE_REQUIRED",
    ),
    "Meeting": dict(
        m="archiveMeeting", sig="Long meetingId, String minutes, String requestKey",
        valid='1L, "会议纪要", "rk1"',
        invalid='null, "会议纪要", "rk1"',
        guard="D2_MEETING_ID_REQUIRED",
    ),
    "RoomBooking": dict(
        m="bookRoom", sig="String roomId, String date, String startAt, String endAt, String requestKey",
        valid='"R1", "2027-01-01", "09:00", "10:00", "rk1"',
        invalid='"", "2027-01-01", "09:00", "10:00", "rk1"',
        guard="D2_ROOM_REQUIRED",
    ),
    "Im": dict(
        m="draftReply", sig="String sessionId, String content, String requestKey",
        valid='"S1", "你好", "rk1"',
        invalid='"S1", "<script>alert(1)</script>", "rk1"',
        guard="D2_IM_SENSITIVE_BLOCKED",
    ),
    "Notice": dict(
        m="publishPolicy", sig="String title, String version, String content, String requestKey",
        valid='"制度标题", "v1", "正文", "rk1"',
        invalid='"制度标题", "", "正文", "rk1"',
        guard="D2_NOTICE_VERSION_REQUIRED",
    ),
    "FileAsset": dict(
        m="renameFile", sig="Long fileId, String newName, String requestKey",
        valid='1L, "新名称", "rk1"',
        invalid='null, "新名称", "rk1"',
        guard="D2_FILE_ID_REQUIRED",
    ),
    "InfoContent": dict(
        m="aiDraft", sig="String title, String columnCode, String content, String requestKey",
        valid='"资讯标题", "COL1", "正文", "rk1"',
        invalid='"资讯标题", "COL1", "<script>x</script>", "rk1"',
        guard="D2_INFO_XSS_BLOCKED",
    ),
    "QaCommunity": dict(
        m="aiAnswer", sig="String title, String content, String requestKey",
        valid='"问题", "回答", "rk1"',
        invalid='"问题", "<script>x</script>", "rk1"',
        guard="D2_QA_CONTENT_UNSAFE",
    ),
    "ExamLearning": dict(
        m="submitExam", sig="Long sessionId, String requestKey",
        valid='1L, "rk1"',
        invalid='null, "rk1"',
        guard="D2_EXAM_SESSION_REQUIRED",
    ),
}

# 与 gen_d2_v2.py 保持一致
PERMS = {
    "Workbench": ("portal:layout:query", "portal:layout:edit"),
    "CollabTaskLifecycle": ("task:task:edit", "task:task:add"),
    "PersonalSpace": ("portal:layout:query", "portal:layout:query"),
    "Schedule": ("task:schedule:edit", "crm:schedule:add"),
    "Meeting": ("portal:layout:query", "portal:panel:edit"),
    "RoomBooking": ("reservation:workbench:view", "reservation:order:reschedule"),
    "Im": ("portal:layout:query", "portal:layout:query"),
    "Notice": ("notice:options:query", "notice:options:add"),
    "FileAsset": ("workbench:file:list", "workbench:file:save"),
    "InfoContent": ("community:group:query", "community:group:add"),
    "QaCommunity": ("answer:question:list", "answer:question:publish"),
    "ExamLearning": ("exam:manage:query", "exam:take:answer"),
}
ACTIONS = {
    "Workbench": "workbench.layout.save",
    "CollabTaskLifecycle": "collab.task.create",
    "PersonalSpace": "personal.items.summary",
    "Schedule": "schedule.create",
    "Meeting": "meeting.archive",
    "RoomBooking": "room.booking.create",
    "Im": "im.draft",
    "Notice": "notice.publish",
    "FileAsset": "file.share",
    "InfoContent": "info.ai.draft",
    "QaCommunity": "qa.ai.answer",
    "ExamLearning": "exam.submit",
}
IDS = {
    "Workbench": "D2-01-01", "CollabTaskLifecycle": "D2-02-01",
    "PersonalSpace": "D2-03-01", "Schedule": "D2-04-01",
    "Meeting": "D2-05-01", "RoomBooking": "D2-05-02",
    "Im": "D2-06-01", "Notice": "D2-07-01",
    "FileAsset": "D2-08-01", "InfoContent": "D2-09-01",
    "QaCommunity": "D2-10-01", "ExamLearning": "D2-10-02",
}


def gen(cap: str):
    c = CASES[cap]
    psave = PERMS[cap][1]
    action = ACTIONS[cap]
    m, sig = c["m"], c["sig"]
    valid, invalid, guard = c["valid"], c["invalid"], c["guard"]

    guard_test = ""
    if guard:
        guard_test = f"""
    @Test
    void shouldRejectUnsafeInput() {{
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {{
            login.when(LoginHelper::getLoginUser).thenReturn(user("{psave}"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service(delegate).{m}({invalid}));
            assertTrue(ex.getMessage().contains("{guard}"));
            verifyNoInteractions(delegate);
            verify(projectionMapper, never()).insert(any(SysD2AiProjection.class));
        }}
    }}
"""
    else:
        guard_test = f"""
    @Test
    @SuppressWarnings("unchecked")
    void shouldNotAcceptActorIdFromCaller() {{
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {{
            login.when(LoginHelper::getLoginUser).thenReturn(user("{psave}"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(delegate.execute(eq("{action}"), eq("000000"), eq(1L), anyMap()))
                    .thenReturn(Map.of("scope", "SELF"));
            Map<String, Object> result = service(delegate).{m}({valid});
            assertEquals(true, result.get("success"));
            ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
            verify(delegate).execute(eq("{action}"), eq("000000"), eq(1L), captor.capture());
            assertFalse(captor.getValue().containsKey("userId"));
            assertFalse(captor.getValue().containsKey("actorId"));
        }}
    }}
"""

    text = f"""package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD2AiProjectionMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.service.D2BusinessDelegate;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** {IDS[cap]} 真双轨行为不变量单测：闸门/幂等/委派/投影/事件。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D2{cap}ActionServiceTest {{

    @Mock SysD2AiProjectionMapper projectionMapper;
    @Mock SysEventOutboxMapper outboxMapper;
    @Mock D2BusinessDelegate delegate;

    private static final class DelegateProvider implements ObjectProvider<D2BusinessDelegate> {{
        private final D2BusinessDelegate target;
        DelegateProvider(D2BusinessDelegate target) {{ this.target = target; }}
        @Override public D2BusinessDelegate getIfAvailable() {{ return target; }}
    }}

    private D2ActionSupport support(D2BusinessDelegate target) {{
        return new D2ActionSupport(outboxMapper, projectionMapper, new ObjectMapper(),
                new DelegateProvider(target));
    }}

    private D2{cap}ActionService service(D2BusinessDelegate target) {{
        return new D2{cap}ActionService(projectionMapper, support(target));
    }}

    private LoginUser user(String... perms) {{
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }}

    @Test
    void shouldRejectWithoutPermission() {{
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {{
            login.when(LoginHelper::getLoginUser).thenReturn(user("unrelated:perm"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service(delegate).{m}({valid}));
            assertTrue(ex.getMessage().contains("D2_FORBIDDEN"));
            verifyNoInteractions(delegate);
            verify(projectionMapper, never()).insert(any(SysD2AiProjection.class));
        }}
    }}

    @Test
    void shouldReplayIdempotently() {{
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {{
            login.when(LoginHelper::getLoginUser).thenReturn(user("{psave}"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysD2AiProjection existing = new SysD2AiProjection();
            existing.setId(99L);
            existing.setTenantId("000000");
            existing.setAction("{action}");
            existing.setPayloadJson("{{\\"bizId\\":\\"B-EXIST\\"}}");
            when(projectionMapper.selectOne(any())).thenReturn(existing);
            Map<String, Object> result = service(delegate).{m}({valid});
            assertEquals(true, result.get("idempotent"));
            assertEquals("B-EXIST", result.get("bizId"));
            assertEquals(99L, result.get("projectionId"));
            verifyNoInteractions(delegate);
            verify(projectionMapper, never()).insert(any(SysD2AiProjection.class));
        }}
    }}
{guard_test}
    @Test
    void shouldFailClosedWhenDelegateMissing() {{
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {{
            login.when(LoginHelper::getLoginUser).thenReturn(user("{psave}"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service(null).{m}({valid}));
            assertTrue(ex.getMessage().contains("D2_DELEGATE_NOT_WIRED"));
            verify(projectionMapper, never()).insert(any(SysD2AiProjection.class));
        }}
    }}

    @Test
    void shouldDelegateAndRecordProjection() {{
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {{
            login.when(LoginHelper::getLoginUser).thenReturn(user("{psave}"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(delegate.execute(eq("{action}"), eq("000000"), eq(1L), anyMap()))
                    .thenReturn(Map.of("bizId", "B-NEW"));
            Map<String, Object> result = service(delegate).{m}({valid});
            assertEquals(true, result.get("success"));
            assertEquals(false, result.get("idempotent"));
            assertEquals("B-NEW", result.get("bizId"));
            verify(delegate).execute(eq("{action}"), eq("000000"), eq(1L), anyMap());
            verify(projectionMapper).insert(any(SysD2AiProjection.class));
            verify(outboxMapper).insert(any(SysEventOutbox.class));
        }}
    }}

    @Test
    void shouldQueryTenantScopedProjections() {{
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {{
            login.when(LoginHelper::getLoginUser).thenReturn(user("{PERMS[cap][0]}"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysD2AiProjection row = new SysD2AiProjection();
            row.setId(1L); row.setTenantId("000000"); row.setAction("{action}");
            when(projectionMapper.selectList(any())).thenReturn(List.of(row));
            assertEquals(1, service(delegate).query("APPLIED").size());
            verify(projectionMapper).selectList(any());
        }}
    }}
}}
"""
    p = TEST / f"D2{cap}ActionServiceTest.java"
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(text, encoding="utf-8", newline="\n")
    return cap


def main():
    out = [gen(cap) for cap in CASES]
    print("regenerated", len(out), "D2 dual-track unit test suites")


if __name__ == "__main__":
    main()

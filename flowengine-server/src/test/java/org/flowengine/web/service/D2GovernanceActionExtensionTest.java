package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.service.D2CollabTaskLifecycleActionPort;
import org.flowengine.system.service.D2ExamLearningActionPort;
import org.flowengine.system.service.D2FileAssetActionPort;
import org.flowengine.system.service.D2ImActionPort;
import org.flowengine.system.service.D2InfoContentActionPort;
import org.flowengine.system.service.D2MeetingActionPort;
import org.flowengine.system.service.D2NoticeActionPort;
import org.flowengine.system.service.D2PersonalSpaceActionPort;
import org.flowengine.system.service.D2QaCommunityActionPort;
import org.flowengine.system.service.D2RoomBookingActionPort;
import org.flowengine.system.service.D2ScheduleActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;

/** D2 协同办公执行扩展：supports 22 码、query 包装 {items,count}、save 委派真实域方法、缺参/缺端口快速失败。 */
@Tag("local")
class D2GovernanceActionExtensionTest {

    private final D2CollabTaskLifecycleActionPort collabTask = mock(D2CollabTaskLifecycleActionPort.class);
    private final D2PersonalSpaceActionPort personal = mock(D2PersonalSpaceActionPort.class);
    private final D2ScheduleActionPort schedule = mock(D2ScheduleActionPort.class);
    private final D2MeetingActionPort meeting = mock(D2MeetingActionPort.class);
    private final D2RoomBookingActionPort roomBooking = mock(D2RoomBookingActionPort.class);
    private final D2ImActionPort im = mock(D2ImActionPort.class);
    private final D2NoticeActionPort notice = mock(D2NoticeActionPort.class);
    private final D2FileAssetActionPort fileAsset = mock(D2FileAssetActionPort.class);
    private final D2InfoContentActionPort infoContent = mock(D2InfoContentActionPort.class);
    private final D2QaCommunityActionPort qa = mock(D2QaCommunityActionPort.class);
    private final D2ExamLearningActionPort exam = mock(D2ExamLearningActionPort.class);

    private static <T> ObjectProvider<T> provider(T target) {
        return new ObjectProvider<T>() {
            @Override
            public T getIfAvailable() {
                return target;
            }
        };
    }

    private D2GovernanceActionExtension extension() {
        return new D2GovernanceActionExtension(
                provider(collabTask), provider(personal), provider(schedule), provider(meeting),
                provider(roomBooking), provider(im), provider(notice), provider(fileAsset),
                provider(infoContent), provider(qa), provider(exam));
    }

    @Test
    void supportsExactlyTheTwentyTwoD2Codes() {
        D2GovernanceActionExtension ext = extension();
        String[] codes = {
                "d2202.query", "d2202.save", "d2203.query", "d2203.save",
                "d2204.query", "d2204.save", "d2205.query", "d2205.save",
                "d2206.query", "d2206.save", "d2207.query", "d2207.save",
                "d2208.query", "d2208.save", "d2209.query", "d2209.save",
                "d2210.query", "d2210.save", "d2211.query", "d2211.save",
                "d2212.query", "d2212.save"};
        for (String code : codes) {
            assertTrue(ext.supports(code), code);
        }
        assertFalse(ext.supports("d8.qa.draft"));
        assertFalse(ext.supports("d30101.save"));
        assertFalse(ext.supports(null));
        assertThrows(IllegalArgumentException.class, () -> ext.execute("unknown", Map.of(), "t1", 1L));
    }

    @Test
    void allQueryActionsWrapProjectionRows() {
        SysD2AiProjection row = new SysD2AiProjection();
        when(collabTask.query("APPLIED")).thenReturn(List.of(row));
        when(personal.query("APPLIED")).thenReturn(List.of(row));
        when(schedule.query("APPLIED")).thenReturn(List.of(row));
        when(meeting.query("APPLIED")).thenReturn(List.of(row));
        when(roomBooking.query("APPLIED")).thenReturn(List.of(row));
        when(im.query("APPLIED")).thenReturn(List.of(row));
        when(notice.query("APPLIED")).thenReturn(List.of(row));
        when(fileAsset.query("APPLIED")).thenReturn(List.of(row));
        when(infoContent.query("APPLIED")).thenReturn(List.of(row));
        when(qa.query("APPLIED")).thenReturn(List.of(row));
        when(exam.query("APPLIED")).thenReturn(List.of(row));

        String[] queryCodes = {
                "d2202.query", "d2203.query", "d2204.query", "d2205.query", "d2206.query",
                "d2207.query", "d2208.query", "d2209.query", "d2210.query", "d2211.query", "d2212.query"};
        D2GovernanceActionExtension ext = extension();
        for (String code : queryCodes) {
            Map<String, Object> result = ext.execute(code, Map.of("status", "APPLIED"), "t1", 1L);
            assertEquals(List.of(row), result.get("items"), code);
            assertEquals(1, result.get("count"), code);
        }

        verify(collabTask).query("APPLIED");
        verify(personal).query("APPLIED");
        verify(schedule).query("APPLIED");
        verify(meeting).query("APPLIED");
        verify(roomBooking).query("APPLIED");
        verify(im).query("APPLIED");
        verify(notice).query("APPLIED");
        verify(fileAsset).query("APPLIED");
        verify(infoContent).query("APPLIED");
        verify(qa).query("APPLIED");
        verify(exam).query("APPLIED");
    }

    @Test
    void queryReturnsEmptyWrapperWhenStatusAbsentAndPortReturnsNull() {
        when(collabTask.query(null)).thenReturn(null);
        when(personal.query(null)).thenReturn(List.of());

        Map<String, Object> nullResult = extension().execute("d2202.query", Map.of(), "t1", 1L);
        assertEquals(List.of(), nullResult.get("items"));
        assertEquals(0, nullResult.get("count"));

        Map<String, Object> emptyResult = extension().execute("d2203.query", null, "t1", 1L);
        assertEquals(List.of(), emptyResult.get("items"));
        assertEquals(0, emptyResult.get("count"));
        verify(collabTask).query(null);
        verify(personal).query(null);
    }

    @Test
    void allSaveActionsDelegateToRealDomainMethods() {
        when(collabTask.createTask(anyString(), any(), anyString())).thenReturn(Map.of("ok", true));
        when(personal.summary(anyString())).thenReturn(Map.of("ok", true));
        when(schedule.createSchedule(anyString(), anyString(), anyString(), anyString())).thenReturn(Map.of("ok", true));
        when(meeting.archiveMeeting(any(), any(), anyString())).thenReturn(Map.of("ok", true));
        when(roomBooking.bookRoom(anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(Map.of("ok", true));
        when(im.draftReply(anyString(), any(), anyString())).thenReturn(Map.of("ok", true));
        when(notice.publishPolicy(anyString(), anyString(), any(), anyString())).thenReturn(Map.of("ok", true));
        when(fileAsset.renameFile(any(), anyString(), anyString())).thenReturn(Map.of("ok", true));
        when(infoContent.aiDraft(anyString(), anyString(), any(), anyString())).thenReturn(Map.of("ok", true));
        when(qa.aiAnswer(anyString(), anyString(), any(), anyString())).thenReturn(Map.of("ok", true));
        when(exam.submitExam(any(), anyString())).thenReturn(Map.of("ok", true));

        D2GovernanceActionExtension ext = extension();

        Map<String, Object> r2202 = ext.execute("d2202.save", Map.of(
                "title", "周报整理", "description", "整理本周进展", "requestKey", "rk-1"), "t1", 1L);
        assertEquals(Boolean.TRUE, r2202.get("ok"));
        verify(collabTask).createTask("周报整理", "整理本周进展", "rk-1");

        ext.execute("d2203.save", Map.of("requestKey", "rk-2"), "t1", 1L);
        verify(personal).summary("rk-2");

        ext.execute("d2204.save", Map.of(
                "title", "日程", "startAt", "2026-12-25T09:00:00", "endAt", "2026-12-25T10:00:00",
                "requestKey", "rk-3"), "t1", 1L);
        verify(schedule).createSchedule("日程", "2026-12-25T09:00:00", "2026-12-25T10:00:00", "rk-3");

        ext.execute("d2205.save", Map.of(
                "meetingId", "11", "minutes", "纪要", "requestKey", "rk-4"), "t1", 1L);
        verify(meeting).archiveMeeting(11L, "纪要", "rk-4");

        ext.execute("d2206.save", Map.of(
                "roomId", "5", "date", "2026-12-25", "startAt", "09:00", "endAt", "10:00",
                "requestKey", "rk-5"), "t1", 1L);
        verify(roomBooking).bookRoom("5", "2026-12-25", "09:00", "10:00", "rk-5");

        ext.execute("d2207.save", Map.of(
                "sessionId", "S-1", "content", "回复内容", "requestKey", "rk-6"), "t1", 1L);
        verify(im).draftReply("S-1", "回复内容", "rk-6");

        ext.execute("d2208.save", Map.of(
                "title", "考勤制度", "version", "V1.0", "content", "正文", "requestKey", "rk-7"), "t1", 1L);
        verify(notice).publishPolicy("考勤制度", "V1.0", "正文", "rk-7");

        ext.execute("d2209.save", Map.of(
                "fileId", "88", "newName", "新名字.docx", "requestKey", "rk-8"), "t1", 1L);
        verify(fileAsset).renameFile(88L, "新名字.docx", "rk-8");

        ext.execute("d2210.save", Map.of(
                "title", "资讯标题", "columnCode", "COL1", "content", "正文", "requestKey", "rk-9"), "t1", 1L);
        verify(infoContent).aiDraft("资讯标题", "COL1", "正文", "rk-9");

        ext.execute("d2211.save", Map.of(
                "title", "问答标题", "content", "回答正文", "categoryId", "1990000000000000001",
                "requestKey", "rk-10"), "t1", 1L);
        verify(qa).aiAnswer("问答标题", "回答正文", 1990000000000000001L, "rk-10");

        ext.execute("d2212.save", Map.of("sessionId", "66", "requestKey", "rk-11"), "t1", 1L);
        verify(exam).submitExam(66L, "rk-11");
    }

    @Test
    void saveAcceptsNumericIdsAndDefaultsRequestKeyToUuid() {
        when(meeting.archiveMeeting(any(), any(), anyString())).thenReturn(Map.of("ok", true));
        when(collabTask.createTask(anyString(), any(), anyString())).thenReturn(Map.of("ok", true));

        extension().execute("d2205.save", Map.of("meetingId", 12L), "t1", 1L);
        ArgumentCaptor<String> rkMeeting = ArgumentCaptor.forClass(String.class);
        verify(meeting).archiveMeeting(eq(12L), isNull(), rkMeeting.capture());
        assertNotNull(rkMeeting.getValue());
        assertFalse(rkMeeting.getValue().isBlank());

        extension().execute("d2202.save", Map.of("title", "无幂等键"), "t1", 1L);
        ArgumentCaptor<String> rkTask = ArgumentCaptor.forClass(String.class);
        verify(collabTask).createTask(eq("无幂等键"), isNull(), rkTask.capture());
        assertNotNull(rkTask.getValue());
        assertFalse(rkTask.getValue().isBlank());
    }

    @Test
    void missingRequiredArgOrNonNumericIdFailsFast() {
        D2GovernanceActionExtension ext = extension();

        IllegalArgumentException noTitle = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("d2202.save", Map.of(), "t1", 1L));
        assertTrue(noTitle.getMessage().contains("[d2202.save]"));
        assertTrue(noTitle.getMessage().contains("title"));

        IllegalArgumentException noVersion = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("d2208.save", Map.of("title", "制度"), "t1", 1L));
        assertTrue(noVersion.getMessage().contains("[d2208.save]"));
        assertTrue(noVersion.getMessage().contains("version"));

        IllegalArgumentException badMeetingId = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("d2205.save", Map.of("meetingId", "abc"), "t1", 1L));
        assertTrue(badMeetingId.getMessage().contains("数字"));

        IllegalArgumentException noNewName = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("d2209.save", Map.of("fileId", "7"), "t1", 1L));
        assertTrue(noNewName.getMessage().contains("newName"));

        IllegalArgumentException noSession = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("d2212.save", Map.of(), "t1", 1L));
        assertTrue(noSession.getMessage().contains("sessionId"));

        IllegalArgumentException noColumn = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("d2210.save", Map.of("title", "标题"), "t1", 1L));
        assertTrue(noColumn.getMessage().contains("columnCode"));
    }

    @Test
    void missingPortFailsFast() {
        D2GovernanceActionExtension noPorts = new D2GovernanceActionExtension(
                provider(null), provider(null), provider(null), provider(null), provider(null),
                provider(null), provider(null), provider(null), provider(null), provider(null), provider(null));

        IllegalStateException queryEx = assertThrows(IllegalStateException.class,
                () -> noPorts.execute("d2202.query", Map.of(), "t1", 1L));
        assertTrue(queryEx.getMessage().contains("[d2202.query]"));
        assertTrue(queryEx.getMessage().contains("端口未装配"));

        IllegalStateException saveEx = assertThrows(IllegalStateException.class,
                () -> noPorts.execute("d2212.save", Map.of("sessionId", "1"), "t1", 1L));
        assertTrue(saveEx.getMessage().contains("[d2212.save]"));
        assertTrue(saveEx.getMessage().contains("端口未装配"));
    }
}

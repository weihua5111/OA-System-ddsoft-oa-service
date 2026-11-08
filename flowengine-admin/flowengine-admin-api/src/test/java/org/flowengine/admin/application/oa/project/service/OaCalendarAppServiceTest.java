package org.flowengine.admin.application.oa.project.service;

import org.flowengine.admin.application.oa.project.dto.CalendarAttachmentDTO;
import org.flowengine.admin.application.oa.project.dto.CalendarCollaboratorRef;
import org.flowengine.admin.application.oa.project.dto.CalendarEventQueryDTO;
import org.flowengine.admin.application.oa.project.dto.CalendarEventSaveRequest;
import org.flowengine.admin.application.oa.project.dto.CalendarEventVO;
import org.flowengine.admin.application.oa.project.dto.CalendarRecurrenceDetailDTO;
import org.flowengine.admin.application.oa.project.dto.CalendarReplySaveRequest;
import org.flowengine.admin.application.oa.project.dto.CalendarReplyVO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.domain.model.oa.calendar.CalendarCollaborator;
import org.flowengine.community.domain.model.oa.calendar.CalendarEvent;
import org.flowengine.community.domain.model.oa.calendar.CalendarReply;
import org.flowengine.community.domain.repository.oa.CalendarCollaboratorRepository;
import org.flowengine.community.domain.repository.oa.CalendarEventRepository;
import org.flowengine.community.domain.repository.oa.CalendarReplyRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261106-chenweihua-个人日历应用服务测试
 *
 * 覆盖：区间查询与关键词过滤、重复事件窗口展开、全天归一化、归属校验、删除。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class OaCalendarAppServiceTest {

    @Mock
    private CalendarEventRepository repository;

    /** 20261107：应用服务新增协同人 / 回复两个依赖，测试必须同步声明，否则 @InjectMocks 注入为 null */
    @Mock
    private CalendarCollaboratorRepository collaboratorRepository;

    @Mock
    private CalendarReplyRepository replyRepository;

    @InjectMocks
    private OaCalendarAppService service;

    private static CalendarEvent event(long id, long userId, String title,
                                       LocalDateTime start, LocalDateTime end, String rule) {
        CalendarEvent event = new CalendarEvent(id);
        event.setUserId(userId);
        event.setTitle(title);
        event.setStartTime(start);
        event.setEndTime(end);
        event.setEventType("personal");
        event.setRecurrenceRule(rule);
        return event;
    }

    private static CalendarEventQueryDTO query(String start, String end, String keyword) {
        CalendarEventQueryDTO query = new CalendarEventQueryDTO();
        query.setStartTime(start);
        query.setEndTime(end);
        query.setKeyword(keyword);
        return query;
    }

    @Test
    void listEvents_filtersByKeywordAndType() {
        LocalDateTime day = LocalDateTime.of(2026, 11, 6, 10, 0);
        when(repository.findByUserIdAndRange(anyLong(), any(), any())).thenReturn(List.of(
            event(1L, 1L, "产品评审会议", day, day.plusHours(1), null),
            event(2L, 1L, "团队周会", day.plusHours(2), day.plusHours(3), null)
        ));
        when(repository.findRecurringByUserId(anyLong(), any())).thenReturn(List.of());

        List<CalendarEventVO> rows = service.listEvents(1L, query("2026-11-01 00:00:00", "2026-11-30 23:59:59", "评审"));

        assertEquals(1, rows.size());
        assertEquals("产品评审会议", rows.get(0).getTitle());
        assertFalse(rows.get(0).getRecurring());
    }

    @Test
    void listEvents_expandsWeeklySeriesInsideWindow() {
        LocalDateTime first = LocalDateTime.of(2026, 11, 2, 9, 0);
        when(repository.findByUserIdAndRange(anyLong(), any(), any())).thenReturn(List.of());
        when(repository.findRecurringByUserId(anyLong(), any())).thenReturn(List.of(
            event(7L, 1L, "每周例会", first, first.plusHours(1), "WEEKLY")
        ));

        List<CalendarEventVO> rows = service.listEvents(1L, query("2026-11-01 00:00:00", "2026-11-30 23:59:59", null));

        // 11-02 / 09 / 16 / 23 / 30 共 5 次发生
        assertEquals(5, rows.size());
        assertEquals("2026-11-02 09:00:00", rows.get(0).getStartTime());
        assertEquals("2026-11-30 09:00:00", rows.get(4).getStartTime());
        assertTrue(rows.get(0).getRecurring());
        assertEquals("7", rows.get(0).getSeriesId());
        // 序列锚点恒定指向首次发生，前端编辑第 N 次发生时据此回填，避免整条序列被挪位
        assertEquals("2026-11-02 09:00:00", rows.get(0).getSeriesStartTime());
        assertEquals("2026-11-02 10:00:00", rows.get(4).getSeriesEndTime());
    }

    @Test
    void listEvents_rejectsOversizedWindow() {
        assertThrows(ServiceException.class,
            () -> service.listEvents(1L, query("2025-01-01 00:00:00", "2026-12-31 23:59:59", null)));
    }

    @Test
    void createEvent_normalizesAllDayAndDefaultsColor() {
        when(repository.save(any(CalendarEvent.class))).thenAnswer(invocation -> {
            CalendarEvent saved = invocation.getArgument(0);
            saved.setId(99L);
            return saved;
        });
        CalendarEventSaveRequest request = new CalendarEventSaveRequest();
        request.setTitle(" 出差 ");
        request.setStartTime("2026-11-06");
        request.setAllDay(true);

        CalendarEventVO vo = service.createEvent(1L, request);

        assertEquals("出差", vo.getTitle());
        assertEquals("2026-11-06 00:00:00", vo.getStartTime());
        assertEquals("2026-11-06 23:59:59", vo.getEndTime());
        assertEquals("#0E62FF", vo.getColor());
        assertEquals("personal", vo.getEventType());
        assertTrue(vo.getAllDay());
    }

    @Test
    void createEvent_rejectsBlankTitle() {
        CalendarEventSaveRequest request = new CalendarEventSaveRequest();
        request.setStartTime("2026-11-06 10:00:00");
        assertThrows(ServiceException.class, () -> service.createEvent(1L, request));
    }

    @Test
    void createEvent_rejectsOverlongLocation() {
        CalendarEventSaveRequest request = new CalendarEventSaveRequest();
        request.setTitle("评审会");
        request.setStartTime("2026-11-06 10:00:00");
        request.setLocation("地".repeat(201));

        assertThrows(ServiceException.class, () -> service.createEvent(1L, request));
    }

    @Test
    void createEvent_trimsLocationAndContent() {
        when(repository.save(any(CalendarEvent.class))).thenAnswer(invocation -> {
            CalendarEvent saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });
        CalendarEventSaveRequest request = new CalendarEventSaveRequest();
        request.setTitle("评审会");
        request.setStartTime("2026-11-06 10:00:00");
        request.setLocation("  3F 会议室  ");
        request.setContent("  带上原型  ");

        CalendarEventVO vo = service.createEvent(1L, request);

        assertEquals("3F 会议室", vo.getLocation());
        assertEquals("带上原型", vo.getContent());
    }

    @Test
    void updateEvent_rejectsForeignEvent() {
        when(repository.findById("1")).thenReturn(Optional.of(
            event(1L, 2L, "别人的日程", LocalDateTime.now(), LocalDateTime.now().plusHours(1), null)
        ));
        CalendarEventSaveRequest request = new CalendarEventSaveRequest();
        request.setTitle("改标题");
        request.setStartTime("2026-11-06 10:00:00");

        assertThrows(ServiceException.class, () -> service.updateEvent(1L, "1", request));
    }

    @Test
    void deleteEvent_removesOwnedSeries() {
        when(repository.findById("1")).thenReturn(Optional.of(
            event(1L, 1L, "自己的日程", LocalDateTime.now(), LocalDateTime.now().plusHours(1), null)
        ));

        service.deleteEvent(1L, "1");

        verify(repository).deleteById("1");
    }

    // ==================== 20261107 协同人 / 回复 / 重复明细 ====================

    private static CalendarCollaborator collaborator(long eventId, long userId, String name) {
        return CalendarCollaborator.of(eventId, userId, name, null);
    }

    private static CalendarCollaboratorRef collaboratorRef(String id, String name) {
        CalendarCollaboratorRef ref = new CalendarCollaboratorRef();
        ref.setId(id);
        ref.setName(name);
        return ref;
    }

    @Test
    @SuppressWarnings("unchecked")
    void createEvent_savesCollaboratorsAsFullReplacement() {
        when(repository.save(any(CalendarEvent.class))).thenAnswer(invocation -> {
            CalendarEvent saved = invocation.getArgument(0);
            saved.setId(101L);
            return saved;
        });
        CalendarEventSaveRequest request = new CalendarEventSaveRequest();
        request.setTitle("需求对齐");
        request.setStartTime("2026-11-10 10:00:00");
        request.setCollaborators(List.of(collaboratorRef("2", "小明"), collaboratorRef("3", "小红")));

        service.createEvent(1L, request);

        ArgumentCaptor<List<CalendarCollaborator>> captor = ArgumentCaptor.forClass(List.class);
        verify(collaboratorRepository).replaceAll(org.mockito.ArgumentMatchers.eq(101L), captor.capture(),
            org.mockito.ArgumentMatchers.eq(1L));
        assertEquals(2, captor.getValue().size());
        assertEquals(2L, captor.getValue().get(0).getUserId());
        assertEquals("小明", captor.getValue().get(0).getUserName());
    }

    @Test
    void createEvent_withoutCollaboratorsField_keepsExistingListUntouched() {
        when(repository.save(any(CalendarEvent.class))).thenAnswer(invocation -> {
            CalendarEvent saved = invocation.getArgument(0);
            saved.setId(102L);
            return saved;
        });
        CalendarEventSaveRequest request = new CalendarEventSaveRequest();
        request.setTitle("不名单");
        request.setStartTime("2026-11-10 10:00:00");

        service.createEvent(1L, request);

        // collaborators=null 表示「本次不维护名单」，不能把已有协同人清空
        verify(collaboratorRepository, never()).replaceAll(anyLong(), anyList(), anyLong());
    }

    @Test
    void listEvents_includesEventsWhereUserIsCollaborator() {
        LocalDateTime day = LocalDateTime.of(2026, 11, 6, 10, 0);
        CalendarEvent own = event(1L, 1L, "自己的日程", day, day.plusHours(1), null);
        CalendarEvent joined = event(9L, 8L, "参与的项目例会", day.plusHours(2), day.plusHours(3), null);
        when(repository.findByUserIdAndRange(anyLong(), any(), any())).thenReturn(List.of(own));
        when(repository.findRecurringByUserId(anyLong(), any())).thenReturn(List.of());
        when(collaboratorRepository.findEventIdsByUserId(1L)).thenReturn(List.of(9L));
        when(repository.findByIds(List.of(9L))).thenReturn(List.of(joined));
        when(collaboratorRepository.findByEventIds(any())).thenReturn(
            List.of(collaborator(9L, 1L, "我"), collaborator(9L, 8L, "所有者")));

        List<CalendarEventVO> rows = service.listEvents(1L, query("2026-11-01 00:00:00", "2026-11-30 23:59:59", null));

        assertEquals(2, rows.size());
        CalendarEventVO joinedRow = rows.stream().filter(item -> "9".equals(item.getId())).findFirst().orElseThrow();
        assertEquals("参与的项目例会", joinedRow.getTitle());
        assertEquals(2, joinedRow.getCollaborators().size());
    }

    @Test
    void getEvent_allowsCollaborator_butRejectsStranger() {
        CalendarEvent foreign = event(5L, 8L, "别人的日程", LocalDateTime.now(), LocalDateTime.now().plusHours(1), null);
        when(repository.findById("5")).thenReturn(Optional.of(foreign));
        when(collaboratorRepository.findByEventId(5L)).thenReturn(List.of(collaborator(5L, 1L, "我")));

        CalendarEventVO vo = service.getEvent(1L, "5");
        assertEquals("别人的日程", vo.getTitle());
        assertEquals(1, vo.getCollaborators().size());

        when(collaboratorRepository.findByEventId(6L)).thenReturn(List.of());
        when(repository.findById("6")).thenReturn(Optional.of(
            event(6L, 8L, "无关日程", LocalDateTime.now(), LocalDateTime.now().plusHours(1), null)));
        assertThrows(ServiceException.class, () -> service.getEvent(1L, "6"));
    }

    @Test
    void addReply_addsMentionedUserAsCollaborator() {
        when(repository.findById("3")).thenReturn(Optional.of(
            event(3L, 1L, "周会", LocalDateTime.now(), LocalDateTime.now().plusHours(1), null)));
        when(replyRepository.save(any(CalendarReply.class))).thenAnswer(invocation -> {
            CalendarReply saved = invocation.getArgument(0);
            saved.setId(77L);
            return saved;
        });
        CalendarReplySaveRequest request = new CalendarReplySaveRequest();
        request.setContent("进度同步 @小明");
        request.setStatus("done");
        CalendarAttachmentDTO file = new CalendarAttachmentDTO();
        file.setOssId("88");
        file.setName("周报.pdf");
        file.setUrl("https://oss.example/88");
        request.setAttachments(List.of(file));
        request.setMentions(List.of(collaboratorRef("2", "小明")));

        CalendarReplyVO vo = service.addReply(1L, "3", request);

        assertEquals("done", vo.getStatus());
        assertEquals(1, vo.getAttachments().size());
        assertEquals("周报.pdf", vo.getAttachments().get(0).getName());
        verify(collaboratorRepository).addIfAbsent(any(CalendarCollaborator.class), org.mockito.ArgumentMatchers.eq(1L));
    }

    @Test
    void addReply_rejectsUnknownStatus() {
        when(repository.findById("3")).thenReturn(Optional.of(
            event(3L, 1L, "周会", LocalDateTime.now(), LocalDateTime.now().plusHours(1), null)));
        CalendarReplySaveRequest request = new CalendarReplySaveRequest();
        request.setContent("x");
        request.setStatus("finished");
        assertThrows(ServiceException.class, () -> service.addReply(1L, "3", request));
    }

    @Test
    void deleteEvent_cascadesCollaboratorsAndReplies() {
        when(repository.findById("4")).thenReturn(Optional.of(
            event(4L, 1L, "要删的日程", LocalDateTime.now(), LocalDateTime.now().plusHours(1), null)));

        service.deleteEvent(1L, "4");

        verify(repository).deleteById("4");
        verify(collaboratorRepository).deleteByEventId(4L);
        verify(replyRepository).deleteByEventId(4L);
    }

    @Test
    void createEvent_weeklyDetailWithEmptyWeekdays_isRejected() {
        CalendarEventSaveRequest request = new CalendarEventSaveRequest();
        request.setTitle("坏周频");
        request.setStartTime("2026-11-10 10:00:00");
        request.setRecurrenceRule("WEEKLY");
        CalendarRecurrenceDetailDTO detail = new CalendarRecurrenceDetailDTO();
        detail.setWeekdays(List.of());
        request.setRecurrenceDetail(detail);

        assertThrows(ServiceException.class, () -> service.createEvent(1L, request));
    }

    @Test
    void listEvents_expandsMonthlySecondMondayByDetail() {
        CalendarEvent series = event(7L, 1L, "每月第二个周一",
            LocalDateTime.of(2026, 10, 15, 10, 0), LocalDateTime.of(2026, 10, 15, 11, 0), "MONTHLY");
        // 手写明细 JSON：与 CalendarRecurrenceDetailDTO 字段名一致，避免测试依赖需 Spring 容器的 JsonUtils
        series.setRecurrenceDetail("{\"byType\":\"weekDay\",\"weekOfMonth\":2,\"weekday\":1}");

        when(repository.findByUserIdAndRange(anyLong(), any(), any())).thenReturn(List.of());
        when(repository.findRecurringByUserId(anyLong(), any())).thenReturn(List.of(series));
        when(collaboratorRepository.findEventIdsByUserId(anyLong())).thenReturn(List.of());
        when(collaboratorRepository.findByEventIds(any())).thenReturn(List.of());

        List<CalendarEventVO> rows = service.listEvents(1L, query("2026-11-01 00:00:00", "2026-11-30 23:59:59", null));

        // 11 月第二个周一 = 11-09；按明细展开只应命中这一天
        assertEquals(1, rows.size());
        assertEquals("2026-11-09 10:00:00", rows.get(0).getStartTime());
        assertTrue(rows.get(0).getRecurring());
    }
}

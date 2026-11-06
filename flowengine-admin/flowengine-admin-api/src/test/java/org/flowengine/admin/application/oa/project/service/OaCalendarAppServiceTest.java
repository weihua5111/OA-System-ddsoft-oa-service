package org.flowengine.admin.application.oa.project.service;

import org.flowengine.admin.application.oa.project.dto.CalendarEventQueryDTO;
import org.flowengine.admin.application.oa.project.dto.CalendarEventSaveRequest;
import org.flowengine.admin.application.oa.project.dto.CalendarEventVO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.domain.model.oa.calendar.CalendarEvent;
import org.flowengine.community.domain.repository.oa.CalendarEventRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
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
}

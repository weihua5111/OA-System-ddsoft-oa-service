package org.flowengine.community.domain.repository.oa;

import org.flowengine.community.domain.model.oa.calendar.CalendarEvent;

import java.util.List;
import java.util.Optional;

/**
 * 日历事件仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface CalendarEventRepository {

    Optional<CalendarEvent> findById(String id);

    List<CalendarEvent> findByUserId(String userId);

    List<CalendarEvent> findByDateRange(String userId, String startDate, String endDate);

    List<CalendarEvent> findByKeyword(String keyword, String userId);

    List<CalendarEvent> findByType(String eventType, String userId);

    CalendarEvent save(CalendarEvent event);

    void deleteById(String id);

    int deleteByUserId(String userId);

    long countByUserId(String userId);

    long countByDateRange(String userId, String startDate, String endDate);

    int updateReminder(String id, Integer remindMinutes);
}

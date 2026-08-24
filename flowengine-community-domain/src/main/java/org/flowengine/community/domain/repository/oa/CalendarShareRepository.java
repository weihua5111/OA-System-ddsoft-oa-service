package org.flowengine.community.domain.repository.oa;

import org.flowengine.community.domain.model.oa.calendar.CalendarShare;

import java.util.List;
import java.util.Optional;

/**
 * 日历分享仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface CalendarShareRepository {

    Optional<CalendarShare> findById(String id);

    List<CalendarShare> findByOwnerId(String ownerId);

    List<CalendarShare> findByTargetIdAndType(String targetId, String shareType);

    List<CalendarShare> findSharedToUser(String userId);

    Optional<CalendarShare> findByCalendarAndTarget(String calendarId, String targetId, String shareType);

    CalendarShare save(CalendarShare share);

    void deleteById(String id);

    int deleteByCalendarId(String calendarId);

    int deleteByOwnerAndTarget(String ownerId, String targetId, String shareType);

    long countByCalendarId(String calendarId);

    long countSharedToUser(String userId);
}

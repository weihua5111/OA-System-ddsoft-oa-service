package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.entity.ImCalendar;

import java.util.List;
import java.util.Optional;

/**
 * IM日历/日程仓储接口
 *
 * @author 陈伟华
 */
public interface ImCalendarRepository {

    Optional<ImCalendar> findById(String id);

    List<ImCalendar> findByUserId(Long userId);

    List<ImCalendar> findAll();

    ImCalendar save(ImCalendar calendar);

    void deleteById(String id);

    void resize(String id, Integer startHour, Integer endHour);

    void drag(String id, Integer startHour, Integer endHour);
}

package org.flowengine.community.domain.repository.oa;

import org.flowengine.community.domain.model.oa.calendar.CalendarReply;

import java.util.List;

/**
 * 20261107-chenweihua-日程工作情况回复仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface CalendarReplyRepository {

    /** 某日程的回复列表（按创建时间正序，详情页时间轴口径） */
    List<CalendarReply> findByEventId(Long eventId);

    /** 追加一条回复 */
    CalendarReply save(CalendarReply reply);

    /** 删除日程时级联清理其回复 */
    void deleteByEventId(Long eventId);
}

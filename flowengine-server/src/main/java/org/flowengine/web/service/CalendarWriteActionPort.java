package org.flowengine.web.service;

import java.util.Map;

/**
 * 个人日历写 Action 的领域端口（20261227-chenweihua）：
 * 与 calendar.event.list / calendar.event.create 同属 /rili-calendar 的 AI 原生入口，
 * 仅声明确定性业务契约，实现委派 OaCalendarAppService，不直写 fe_oa_calendar_event。
 */
public interface CalendarWriteActionPort {

    /** 编辑本人日程（仅所有者可改，标题与开始时间必填）。 */
    Map<String, Object> updateEvent(String eventId, String title, String startTime, String endTime,
                                    String content, String location, Boolean allDay, String eventType,
                                    String color, Integer remindMinutes, String recurrenceRule);

    /** 删除本人日程（仅所有者可删，连同协同人与回复一并清理）。 */
    Map<String, Object> deleteEvent(String eventId);
}

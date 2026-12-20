package org.flowengine.meeting.domain.model.meeting.query;

import java.time.LocalDate;

/**
 * 会议分页筛选条件，列表/卡片/日历三视图共用。
 */
public record MeetingQuery(String status, String type, String keyword, String host,
                           LocalDate dateFrom, LocalDate dateTo, Long hostUserId) {
}

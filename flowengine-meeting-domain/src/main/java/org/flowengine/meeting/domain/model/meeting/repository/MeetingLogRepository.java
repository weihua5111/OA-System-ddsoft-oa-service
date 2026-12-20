package org.flowengine.meeting.domain.model.meeting.repository;

import org.flowengine.meeting.domain.model.meeting.entity.MeetingLog;

import java.util.List;

public interface MeetingLogRepository {

    void save(MeetingLog log);

    List<MeetingLog> findByMeetingId(Long meetingId);

    /** 一次取回多场会议日志，供详情聚合消除 N+1。 */
    List<MeetingLog> findByMeetingIds(List<Long> meetingIds);
}

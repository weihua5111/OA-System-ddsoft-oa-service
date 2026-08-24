package org.flowengine.community.domain.repository.oa;

import org.flowengine.community.domain.model.oa.meeting.MeetingAttendee;

import java.util.List;
import java.util.Optional;

/**
 * 会议参与者仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface MeetingAttendeeRepository {

    Optional<MeetingAttendee> findById(String id);

    List<MeetingAttendee> findByMeetingId(String meetingId);

    List<MeetingAttendee> findByUserId(String userId);

    Optional<MeetingAttendee> findByMeetingAndUser(String meetingId, String userId);

    MeetingAttendee save(MeetingAttendee attendee);

    void deleteById(String id);

    int upsertAttendee(String meetingId, String userId, String type, String joinFlag, String memo);

    List<MeetingAttendee> findByDeptId(String deptId);

    int upsertAttendeeDept(String meetingId, String deptId, String memo);
}

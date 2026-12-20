package org.flowengine.meeting.domain.model.meeting.repository;

import org.flowengine.meeting.domain.model.meeting.entity.Participant;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface ParticipantRepository {

    Participant save(Participant participant);

    List<Participant> saveAll(List<Participant> participants);

    List<Participant> findByMeetingId(Long meetingId);

    /** 一次取回该会议全部未删除参与人姓名，供批量去重，避免逐个查询的 N+1。 */
    Set<String> findNamesByMeetingId(Long meetingId);

    Optional<Participant> findByMeetingIdAndName(Long meetingId, String name);

    void markSignin(Long meetingId, String name);

    void deleteById(Long id);
}

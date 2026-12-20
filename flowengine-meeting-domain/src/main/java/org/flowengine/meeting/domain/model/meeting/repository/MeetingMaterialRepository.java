package org.flowengine.meeting.domain.model.meeting.repository;

import org.flowengine.meeting.domain.model.meeting.entity.MeetingMaterial;

import java.util.List;
import java.util.Optional;

public interface MeetingMaterialRepository {

    MeetingMaterial save(MeetingMaterial material);

    Optional<MeetingMaterial> findById(Long id);

    List<MeetingMaterial> findByMeetingId(Long meetingId);

    void deleteById(Long id);

    long countByMeetingId(Long meetingId);
}

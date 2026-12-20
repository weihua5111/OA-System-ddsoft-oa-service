package org.flowengine.meeting.domain.model.meeting.repository;

import org.flowengine.meeting.domain.model.meeting.entity.Minutes;

import java.util.Optional;

public interface MinutesRepository {

    Minutes save(Minutes minutes);

    Optional<Minutes> findByMeetingId(Long meetingId);
}

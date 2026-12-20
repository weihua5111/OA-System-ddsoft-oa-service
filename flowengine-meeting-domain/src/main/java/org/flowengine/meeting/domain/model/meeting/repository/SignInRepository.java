package org.flowengine.meeting.domain.model.meeting.repository;

import org.flowengine.meeting.domain.model.meeting.entity.SignIn;

import java.util.List;
import java.util.Optional;

public interface SignInRepository {

    SignIn save(SignIn signIn);

    List<SignIn> findByMeetingId(Long meetingId);

    Optional<SignIn> findByMeetingIdAndName(Long meetingId, String name);

    /** 统计聚合一次取回全部签到记录数，禁逐会议 count。 */
    long countAll();
}

package org.flowengine.oaproject.meeting.domain.service.meeting;

import org.flowengine.oaproject.meeting.domain.model.meeting.Meeting;
import org.flowengine.oaproject.meeting.domain.repository.meeting.MeetingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 会议领域服务
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class MeetingDomainService {

    private static final Logger log = LoggerFactory.getLogger(MeetingDomainService.class);

    private final MeetingRepository meetingRepository;

    public MeetingDomainService(MeetingRepository meetingRepository) {
        this.meetingRepository = meetingRepository;
    }

    public void createMeeting(Meeting meeting) {
        meetingRepository.save(meeting);
        log.info("会议创建成功: id={}", meeting.getId());
    }
}
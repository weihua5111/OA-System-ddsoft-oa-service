package org.flowengine.meeting.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.meeting.domain.model.meeting.entity.Meeting;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingRepository;
import org.flowengine.meeting.domain.service.MeetingStateMachine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 会议归档应用服务。归档/恢复是归档态唯一允许的逆向写路径，绕过通用只读守卫、由状态机单独把关。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class ArchiveAppService {

    private final MeetingRepository meetingRepository;
    private final MeetingGuard guard;
    private final MeetingLogWriter logWriter;

    /** 归档：completed → archived，写 archived_at。 */
    public void archive(Long id) {
        Meeting meeting = guard.find(id);
        MeetingStateMachine.requireTransition(meeting.getStatus(), MeetingStateMachine.ARCHIVED);
        meeting.setStatus(MeetingStateMachine.ARCHIVED);
        meeting.setArchivedAt(LocalDateTime.now());
        meetingRepository.save(meeting);
        logWriter.append(id, "归档会议", "归档会议：" + meeting.getTitle());
    }

    /** 恢复归档：archived → completed，唯一允许从归档态流出的端点。 */
    public void restore(Long id) {
        Meeting meeting = guard.find(id);
        MeetingStateMachine.requireTransition(meeting.getStatus(), MeetingStateMachine.COMPLETED);
        meeting.setStatus(MeetingStateMachine.COMPLETED);
        meeting.setArchivedAt(null);
        meetingRepository.save(meeting);
        logWriter.append(id, "恢复归档", "恢复归档：" + meeting.getTitle());
    }
}

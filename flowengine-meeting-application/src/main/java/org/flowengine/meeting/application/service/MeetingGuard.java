package org.flowengine.meeting.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.meeting.domain.model.meeting.entity.Meeting;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingRepository;
import org.flowengine.meeting.domain.service.MeetingStateMachine;
import org.springframework.stereotype.Component;

/**
 * 会议写操作统一守卫：存在性 + 归档/取消只读，避免每个 AppService 重复取会议与判状态。
 */
@Component
@RequiredArgsConstructor
public class MeetingGuard {

    private final MeetingRepository meetingRepository;

    /** 取会议并校验可写（archived/cancelled 拒绝）。写用例入口统一调用。 */
    public Meeting writable(Long id) {
        Meeting meeting = find(id);
        MeetingStateMachine.requireWritable(meeting.getStatus());
        return meeting;
    }

    /** 仅取会议，用于只读查询。 */
    public Meeting find(Long id) {
        return meetingRepository.findById(id)
                .orElseThrow(() -> new ServiceException("会议不存在或已被删除"));
    }
}

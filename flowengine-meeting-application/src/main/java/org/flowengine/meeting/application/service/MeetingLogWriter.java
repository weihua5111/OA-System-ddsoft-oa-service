package org.flowengine.meeting.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.meeting.domain.model.meeting.entity.MeetingLog;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingLogRepository;
import org.springframework.stereotype.Component;

/**
 * 操作日志统一写入口。各 AppService 只描述动作，不重复构造日志实体与取当前操作人。
 */
@Component
@RequiredArgsConstructor
public class MeetingLogWriter {

    private final MeetingLogRepository logRepository;

    /**
     * 追加一条操作日志。operator 取登录用户名，未登录场景（如扫码签到）允许为空，由前端展示兜底。
     */
    public void append(Long meetingId, String action, String detail) {
        MeetingLog log = new MeetingLog();
        log.setMeetingId(meetingId);
        log.setAction(action);
        log.setDetail(detail);
        log.setOperator(SecurityUtils.getUsername());
        logRepository.save(log);
    }
}

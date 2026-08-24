package org.flowengine.community.application.oa.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.oa.meeting.dto.MeetingMinutesCreateDTO;
import org.flowengine.community.application.oa.meeting.dto.MeetingMinutesVO;
import org.flowengine.community.application.oa.meeting.dto.MeetingSigninDTO;
import org.flowengine.community.application.oa.meeting.dto.MeetingSigninVO;
import org.flowengine.community.domain.service.oa.OaMeetingExtendDomainService;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OA会议扩展服务 - 应用层门面，委托给 DomainService
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class OaMeetingExtendService {

    private final OaMeetingExtendDomainService domainService;

    public List<MeetingSigninVO> findSigninList(String meetingId) {
        @SuppressWarnings("unchecked")
        List<Object> list = domainService.findSigninList(meetingId);
        return (List<MeetingSigninVO>) (List<?>) list;
    }

    public String signin(MeetingSigninDTO dto, String userId) {
        Map<String, Object> data = new HashMap<>();
        data.put("meetingId", dto.getMeetingId());
        data.put("signInType", dto.getSigninType());
        return domainService.signin(data, userId);
    }

    public List<MeetingMinutesVO> findMinutesList(String meetingId) {
        @SuppressWarnings("unchecked")
        List<Object> list = domainService.findMinutesList(meetingId);
        return (List<MeetingMinutesVO>) (List<?>) list;
    }

    public MeetingMinutesVO findMinutesDetail(String id) {
        return (MeetingMinutesVO) domainService.findMinutesDetail(id);
    }

    public String createMinutes(MeetingMinutesCreateDTO dto, String userId) {
        Map<String, Object> data = poToMap(dto);
        return domainService.createMinutes(data, userId);
    }

    public void updateMinutes(String id, MeetingMinutesCreateDTO dto, String userId) {
        Map<String, Object> data = poToMap(dto);
        data.put("id", id);
        domainService.updateMinutes(id, data, userId);
    }

    public void publishMinutes(String id, String userId) {
        domainService.publishMinutes(id, userId);
    }

    public void deleteMinutes(String id, String userId) {
        domainService.deleteMinutes(id, userId);
    }

    public Map<String, Object> sendMeetingNotification(String meetingId, String content, String remindTo, String userId) {
        Map<String, Object> data = Map.of(
                "meetingId", meetingId,
                "content", content,
                "remindTo", remindTo
        );
        return domainService.sendMeetingNotification(data, userId);
    }

    private Map<String, Object> poToMap(MeetingMinutesCreateDTO dto) {
        Map<String, Object> m = new HashMap<>();
        m.put("meetingId", dto.getMeetingId());
        m.put("minutesTitle", dto.getTitle());
        m.put("minutesContent", dto.getContent());
        m.put("attenderIds", dto.getAttenderIds());
        m.put("attenderNames", dto.getAttenderNames());
        m.put("minutesFile", dto.getMinutesFile());
        return m;
    }
}
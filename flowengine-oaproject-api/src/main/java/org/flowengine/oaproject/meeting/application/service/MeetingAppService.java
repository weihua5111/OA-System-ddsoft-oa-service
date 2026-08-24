package org.flowengine.oaproject.meeting.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.oaproject.meeting.application.dto.MeetingCreateDTO;
import org.flowengine.oaproject.meeting.application.dto.MeetingQueryDTO;
import org.flowengine.oaproject.meeting.application.dto.MeetingUpdateDTO;
import org.flowengine.oaproject.meeting.application.vo.MeetingVO;

public interface MeetingAppService {

    IPage<MeetingVO> queryMeetingPage(MeetingQueryDTO query);

    MeetingVO getMeetingDetail(Long id);

    Long createMeeting(MeetingCreateDTO dto, Long userId, String userName);

    void updateMeeting(MeetingUpdateDTO dto, Long userId, String userName);

    void deleteMeeting(Long id, Long userId, String userName);

    void startMeeting(Long id, Long userId);

    void finishMeeting(Long id, Long userId);

    void cancelMeeting(Long id, Long userId, String reason);
}

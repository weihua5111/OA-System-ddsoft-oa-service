package org.flowengine.admin.application.meeting.service;

import org.flowengine.admin.application.meeting.dto.MinutesSaveDTO;
import org.flowengine.admin.application.meeting.vo.MeetingMinutesVO;

import java.util.List;

/**
 * 会议纪要服务接口
 *
 * @author 陈伟华
 */
public interface IMeetingMinutesService {

    /**
     * 获取会议纪要列表
     */
    List<MeetingMinutesVO> getMeetingMinutesList(String meetingId);

    /**
     * 保存会议纪要
     */
    String saveMinutes(MinutesSaveDTO dto);

    /**
     * 删除会议纪要
     */
    boolean deleteMinutes(String id);
}

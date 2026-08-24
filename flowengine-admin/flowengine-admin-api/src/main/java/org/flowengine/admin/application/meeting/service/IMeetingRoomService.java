package org.flowengine.admin.application.meeting.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.IService;
import org.flowengine.admin.application.meeting.dto.MeetingRoomQueryDTO;
import org.flowengine.admin.application.meeting.dto.MeetingRoomSaveDTO;
import org.flowengine.admin.application.meeting.vo.MeetingRoomVO;

import java.util.List;

/**
 * 会议室管理服务接口
 *
 * @author 陈伟华
 */
public interface IMeetingRoomService {

    /**
     * 分页查询会议室列表
     */
    IPage<MeetingRoomVO> listPage(MeetingRoomQueryDTO dto);

    /**
     * 获取会议室下拉列表
     */
    List<MeetingRoomVO> getSelectList();

    /**
     * 获取会议室详情
     */
    MeetingRoomVO getDetail(String id);

    /**
     * 保存会议室
     */
    String saveMeetingRoom(MeetingRoomSaveDTO dto);

    /**
     * 删除会议室
     */
    boolean deleteMeetingRoom(String id);

    /**
     * 获取会议室使用情况
     */
    List<MeetingRoomVO> getRoomUsageList(String roomId);
}

package org.flowengine.admin.infrastructure.meeting.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.application.meeting.dto.MeetingRoomQueryDTO;
import org.flowengine.admin.application.meeting.vo.MeetingRoomVO;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingRoomEntity;

/**
 * 会议室Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface OaMeetingRoomMapper extends BaseMapper<OaMeetingRoomEntity> {

    /**
     * 分页查询会议室列表
     */
    IPage<MeetingRoomVO> selectMeetingRoomPage(Page<MeetingRoomVO> page, @Param("dto") MeetingRoomQueryDTO dto);
}

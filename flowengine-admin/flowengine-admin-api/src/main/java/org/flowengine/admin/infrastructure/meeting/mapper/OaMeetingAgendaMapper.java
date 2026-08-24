package org.flowengine.admin.infrastructure.meeting.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingAgendaEntity;

/**
 * 会议议程Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface OaMeetingAgendaMapper extends BaseMapper<OaMeetingAgendaEntity> {

    /**
     * 根据会议ID删除所有议程
     */
    int deleteByMeetingId(@Param("meetingId") String meetingId);
}

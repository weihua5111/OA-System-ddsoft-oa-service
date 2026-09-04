package org.flowengine.admin.infrastructure.meeting.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingMinutesEntity;

import java.util.List;

/**
 * 会议纪要Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface OaMeetingMinutesMapper extends BaseMapper<OaMeetingMinutesEntity> {

    /**
     * 根据会议ID删除所有纪要
     */
    int deleteByMeetingId(@Param("meetingId") String meetingId);

    /**
     * 根据会议ID查询纪要列表
     */
    List<OaMeetingMinutesEntity> selectByMeetingId(@Param("meetingId") String meetingId);
}

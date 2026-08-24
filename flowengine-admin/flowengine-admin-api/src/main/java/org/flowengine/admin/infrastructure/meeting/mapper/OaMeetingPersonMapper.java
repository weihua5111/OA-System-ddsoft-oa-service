package org.flowengine.admin.infrastructure.meeting.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingPersonEntity;

/**
 * 会议参与人Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface OaMeetingPersonMapper extends BaseMapper<OaMeetingPersonEntity> {

    /**
     * 根据会议ID删除所有参与人
     */
    int deleteByMeetingId(@Param("meetingId") String meetingId);

    /**
     * 统计会议参与人数
     */
    int countByMeetingId(@Param("meetingId") String meetingId);
}

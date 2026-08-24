package org.flowengine.admin.infrastructure.meeting.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingDeptPersonEntity;

/**
 * 会议部门人员Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface OaMeetingDeptPersonMapper extends BaseMapper<OaMeetingDeptPersonEntity> {

    /**
     * 根据会议ID删除所有部门人员
     */
    int deleteByMeetingId(@Param("meetingId") String meetingId);
}

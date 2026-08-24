package org.flowengine.admin.infrastructure.meeting.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingDeptEntity;

/**
 * 会议部门Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface OaMeetingDeptMapper extends BaseMapper<OaMeetingDeptEntity> {

    /**
     * 根据会议ID删除所有部门
     */
    int deleteByMeetingId(@Param("meetingId") String meetingId);
}

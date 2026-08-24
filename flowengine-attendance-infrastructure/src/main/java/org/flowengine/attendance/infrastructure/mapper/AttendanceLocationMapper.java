package org.flowengine.attendance.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.attendance.infrastructure.persistence.po.AttendanceLocationPO;

/**
 * 考勤地点 Mapper
 */
@Mapper
public interface AttendanceLocationMapper extends BaseMapper<AttendanceLocationPO> {

}
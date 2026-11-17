package org.flowengine.crm.attendance.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceLocationPO;

/**
 * 考勤地点 Mapper
 */
@Mapper
public interface AttendanceLocationMapper extends BaseMapper<AttendanceLocationPO> {

}
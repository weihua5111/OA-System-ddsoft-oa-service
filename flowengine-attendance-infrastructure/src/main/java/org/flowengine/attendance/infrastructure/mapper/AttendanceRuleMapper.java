package org.flowengine.attendance.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.attendance.infrastructure.persistence.po.AttendanceRulePO;

/**
 * 考勤规则 Mapper
 */
@Mapper
public interface AttendanceRuleMapper extends BaseMapper<AttendanceRulePO> {

}
package org.flowengine.crm.attendance.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceRulePO;

/**
 * 考勤规则 Mapper
 */
@Mapper
public interface AttendanceRuleMapper extends BaseMapper<AttendanceRulePO> {

}
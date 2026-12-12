package org.flowengine.crm.attendance.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceConfigPO;

/**
 * 考勤配置 Mapper
 */
@Mapper
public interface AttendanceConfigMapper extends BaseMapper<AttendanceConfigPO> {

    /**
     * 获取考勤配置（唯一记录）
     */
    @Select("SELECT * FROM attendance_config WHERE del_flag = '0' LIMIT 1")
    AttendanceConfigPO findConfig();

    /**
     * 获取打卡时间限制状态
     */
    @Select("SELECT limit_enabled FROM attendance_config WHERE del_flag = '0' LIMIT 1")
    String getLimitEnabled();
}
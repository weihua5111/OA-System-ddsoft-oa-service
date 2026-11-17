package org.flowengine.crm.attendance.domain.repository;

import org.flowengine.crm.attendance.domain.entity.AttendanceConfig;

/**
 * 考勤配置仓储接口
 */
public interface AttendanceConfigRepository {

    /**
     * 获取考勤配置
     */
    AttendanceConfig findConfig();

    /**
     * 保存考勤配置
     */
    void save(AttendanceConfig config);

    /**
     * 更新考勤配置
     */
    void update(AttendanceConfig config);

    /**
     * 获取是否启用打卡时间限制
     */
    String getLimitEnabled();
}
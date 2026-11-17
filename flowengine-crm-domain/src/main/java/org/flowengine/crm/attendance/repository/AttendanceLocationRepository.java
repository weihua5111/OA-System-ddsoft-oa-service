package org.flowengine.crm.attendance.domain.repository;

import org.flowengine.crm.attendance.domain.entity.AttendanceLocation;

import java.util.List;

/**
 * 考勤地点仓储接口
 */
public interface AttendanceLocationRepository {

    /**
     * 根据ID查询
     */
    AttendanceLocation findById(Long id);

    /**
     * 查询用户关联的考勤地点
     */
    AttendanceLocation findByUserId(Long userId);

    /**
     * 查询所有考勤地点
     */
    List<AttendanceLocation> findAll();

    /**
     * 保存考勤地点
     */
    void save(AttendanceLocation location);

    /**
     * 更新考勤地点
     */
    void update(AttendanceLocation location);

    /**
     * 删除考勤地点
     */
    void deleteById(Long id);

    /**
     * 根据地点名称查询
     */
    AttendanceLocation findByName(String name);
}
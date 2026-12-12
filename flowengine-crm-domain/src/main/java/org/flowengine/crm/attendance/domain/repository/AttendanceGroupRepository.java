package org.flowengine.crm.attendance.domain.repository;

import org.flowengine.crm.attendance.domain.entity.AttendanceGroup;

import java.util.List;

/**
 * 考勤组仓储接口
 */
public interface AttendanceGroupRepository {

    /**
     * 根据ID查询
     */
    AttendanceGroup findById(Long id);

    /**
     * 根据UUID查询
     */
    AttendanceGroup findByUuid(String uuid);

    /**
     * 查询用户的考勤组
     */
    List<AttendanceGroup> findByUserId(Long userId);

    /**
     * 根据时间段查询考勤组
     */
    AttendanceGroup findByTimeRange(String startTime, String endTime);

    /**
     * 查询所有考勤组
     */
    List<AttendanceGroup> findAll();

    /**
     * 保存考勤组
     */
    void save(AttendanceGroup group);

    /**
     * 更新考勤组
     */
    void update(AttendanceGroup group);

    /**
     * 删除考勤组
     */
    void deleteById(Long id);

    /**
     * 检查时间是否冲突
     */
    boolean existsTimeConflict(String startTime, String endTime, Long excludeId);
}
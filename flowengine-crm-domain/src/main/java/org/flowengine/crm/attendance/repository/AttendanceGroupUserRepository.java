package org.flowengine.crm.attendance.domain.repository;

import org.flowengine.crm.attendance.domain.entity.AttendanceGroupUser;

import java.util.List;

/**
 * 考勤组用户关联仓储接口
 */
public interface AttendanceGroupUserRepository {

    /**
     * 根据ID查询
     */
    AttendanceGroupUser findById(Long id);

    /**
     * 根据UUID查询用户列表
     */
    List<AttendanceGroupUser> findByUuid(String uuid);

    /**
     * 根据用户ID查询
     */
    List<AttendanceGroupUser> findByUserId(Long userId);

    /**
     * 保存
     */
    void save(AttendanceGroupUser groupUser);

    /**
     * 删除
     */
    void deleteById(Long id);

    /**
     * 检查用户是否已关联
     */
    boolean existsByUserId(Long userId);
}
package org.flowengine.crm.attendance.domain.repository;

import org.flowengine.crm.attendance.domain.entity.AttendanceUser;

import java.util.List;

/**
 * 考勤用户仓储接口
 */
public interface AttendanceUserRepository {

    /**
     * 根据ID查询
     */
    AttendanceUser findById(Long id);

    /**
     * 根据用户ID查询
     */
    AttendanceUser findByUserId(Long userId);

    /**
     * 根据用户类型查询用户
     */
    List<AttendanceUser> findByUserType(String userType);

    /**
     * 查询考勤地点下的所有用户
     */
    List<AttendanceUser> findByLocationId(Long locationId);

    /**
     * 保存用户
     */
    void save(AttendanceUser user);

    /**
     * 批量保存用户
     */
    void saveAll(List<AttendanceUser> users);

    /**
     * 更新用户
     */
    void update(AttendanceUser user);

    /**
     * 删除用户
     */
    void deleteById(Long id);

    /**
     * 检查用户是否存在
     */
    boolean existsByUserId(Long userId);

    /**
     * 检查用户是否已关联考勤地点
     */
    boolean existsByUserIdAndLocationId(Long userId, Long locationId);
}
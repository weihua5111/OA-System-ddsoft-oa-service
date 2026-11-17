package org.flowengine.crm.attendance.domain.repository;

import org.flowengine.crm.attendance.domain.entity.AttendanceRule;

import java.util.List;

/**
 * 考勤规则仓储接口
 */
public interface AttendanceRuleRepository {

    /**
     * 根据ID查询
     */
    AttendanceRule findById(Long id);

    /**
     * 根据考勤组ID查询规则
     */
    List<AttendanceRule> findByGroupId(Long groupId);

    /**
     * 查询所有规则
     */
    List<AttendanceRule> findAll();

    /**
     * 保存规则
     */
    void save(AttendanceRule rule);

    /**
     * 更新规则
     */
    void update(AttendanceRule rule);

    /**
     * 删除规则
     */
    void deleteById(Long id);
}
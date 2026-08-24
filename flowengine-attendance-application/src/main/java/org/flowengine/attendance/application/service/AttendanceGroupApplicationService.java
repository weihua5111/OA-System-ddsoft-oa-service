package org.flowengine.attendance.application.service;

import org.flowengine.attendance.application.dto.AttendanceGroupRequestDTO;
import org.flowengine.attendance.application.dto.AttendanceRuleRequestDTO;
import org.flowengine.attendance.domain.model.entity.AttendanceGroup;
import org.flowengine.attendance.domain.model.entity.AttendanceRule;

import java.util.List;

/**
 * 考勤组管理应用服务接口
 */
public interface AttendanceGroupApplicationService {

    /**
     * 创建考勤组
     */
    void createGroup(AttendanceGroupRequestDTO request, String operator);

    /**
     * 更新考勤组
     */
    void updateGroup(AttendanceGroupRequestDTO request, String operator);

    /**
     * 删除考勤组
     */
    void deleteGroup(Long id);

    /**
     * 获取考勤组列表
     */
    List<AttendanceGroup> getGroupList();

    /**
     * 获取考勤组详情
     */
    AttendanceGroup getGroupById(Long id);

    /**
     * 获取用户考勤组列表
     */
    List<AttendanceGroup> getUserGroups(Long userId);

    /**
     * 创建考勤规则
     */
    void createRule(AttendanceRuleRequestDTO request, String operator);

    /**
     * 更新考勤规则
     */
    void updateRule(AttendanceRuleRequestDTO request, String operator);

    /**
     * 删除考勤规则
     */
    void deleteRule(Long id);

    /**
     * 获取考勤规则列表
     */
    List<AttendanceRule> getRuleList();

    /**
     * 获取考勤规则详情
     */
    AttendanceRule getRuleById(Long id);

    /**
     * 获取考勤组的规则
     */
    List<AttendanceRule> getRulesByGroupId(Long groupId);
}
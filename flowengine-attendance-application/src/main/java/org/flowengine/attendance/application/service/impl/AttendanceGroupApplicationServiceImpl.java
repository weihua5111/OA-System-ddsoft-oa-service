package org.flowengine.attendance.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.attendance.application.dto.AttendanceGroupRequestDTO;
import org.flowengine.attendance.application.dto.AttendanceRuleRequestDTO;
import org.flowengine.attendance.application.service.AttendanceGroupApplicationService;
import org.flowengine.attendance.domain.model.entity.AttendanceGroup;
import org.flowengine.attendance.domain.model.entity.AttendanceGroupUser;
import org.flowengine.attendance.domain.model.entity.AttendanceRule;
import org.flowengine.attendance.domain.model.entity.AttendanceUser;
import org.flowengine.attendance.domain.repository.AttendanceGroupRepository;
import org.flowengine.attendance.domain.repository.AttendanceGroupUserRepository;
import org.flowengine.attendance.domain.repository.AttendanceRuleRepository;
import org.flowengine.attendance.domain.repository.AttendanceUserRepository;
import org.flowengine.attendance.infrastructure.mapper.AttendanceGroupUserMapper;
import org.flowengine.attendance.infrastructure.mapper.AttendanceUserMapper;
import org.flowengine.attendance.infrastructure.persistence.po.AttendanceGroupUserPO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * 考勤组管理应用服务实现
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class AttendanceGroupApplicationServiceImpl implements AttendanceGroupApplicationService {

    private final AttendanceGroupRepository groupRepository;
    private final AttendanceRuleRepository ruleRepository;
    private final AttendanceUserRepository userRepository;
    private final AttendanceGroupUserMapper groupUserMapper;
    private final AttendanceUserMapper userMapper;

    @Override
    @Transactional
    public void createGroup(AttendanceGroupRequestDTO request, String operator) {
        log.info("创建考勤组: {}", request.getGroupName());

        // 检查时间是否冲突
        if (groupRepository.existsTimeConflict(request.getStartTime(), request.getEndTime(), null)) {
            throw new ServiceException("考勤时间段与已有规则冲突");
        }

        String uuid = UUID.randomUUID().toString().replace("-", "");

        // 创建考勤组
        AttendanceGroup group = new AttendanceGroup();
        group.setGroupName(request.getGroupName());
        group.setUuid(uuid);
        group.setStartTime(request.getStartTime());
        group.setEndTime(request.getEndTime());
        group.setEnable(request.getEnable() != null ? request.getEnable() : "1");
        group.setCreateBy(operator);
        group.setDelFlag("0");

        groupRepository.save(group);

        // 关联用户
        if (request.getUserIds() != null && !request.getUserIds().isEmpty()) {
            for (Long userId : request.getUserIds()) {
                AttendanceGroupUser groupUser = new AttendanceGroupUser();
                groupUser.setUuid(uuid);
                groupUser.setUserId(userId);
                groupUser.setCreateBy(operator);
                groupUser.setDelFlag("0");

                AttendanceGroupUserPO po = new AttendanceGroupUserPO();
                po.setUuid(uuid);
                po.setUserId(userId);
                po.setCreateBy(operator);
                po.setDelFlag("0");
                groupUserMapper.insert(po);
            }
        }

        log.info("考勤组创建成功，ID: {}", group.getId());
    }

    @Override
    @Transactional
    public void updateGroup(AttendanceGroupRequestDTO request, String operator) {
        log.info("更新考勤组: {}", request.getId());

        AttendanceGroup group = groupRepository.findById(request.getId());
        if (group == null) {
            throw new ServiceException("考勤组不存在");
        }

        // 检查时间是否冲突
        if (groupRepository.existsTimeConflict(request.getStartTime(), request.getEndTime(), request.getId())) {
            throw new ServiceException("考勤时间段与已有规则冲突");
        }

        group.setGroupName(request.getGroupName());
        group.setStartTime(request.getStartTime());
        group.setEndTime(request.getEndTime());
        group.setEnable(request.getEnable() != null ? request.getEnable() : "1");
        group.setUpdateBy(operator);

        groupRepository.update(group);

        log.info("考勤组更新成功");
    }

    @Override
    @Transactional
    public void deleteGroup(Long id) {
        log.info("删除考勤组: {}", id);
        groupRepository.deleteById(id);
    }

    @Override
    public List<AttendanceGroup> getGroupList() {
        return groupRepository.findAll();
    }

    @Override
    public AttendanceGroup getGroupById(Long id) {
        return groupRepository.findById(id);
    }

    @Override
    public List<AttendanceGroup> getUserGroups(Long userId) {
        return groupRepository.findByUserId(userId);
    }

    @Override
    @Transactional
    public void createRule(AttendanceRuleRequestDTO request, String operator) {
        log.info("创建考勤规则: {}", request.getRuleName());

        AttendanceRule rule = new AttendanceRule();
        rule.setRuleName(request.getRuleName());
        rule.setWorkStartTime(request.getWorkStartTime());
        rule.setWorkEndTime(request.getWorkEndTime());
        rule.setLateAllowMinutes(request.getLateAllowMinutes());
        rule.setEarlyLeaveAllowMinutes(request.getEarlyLeaveAllowMinutes());
        rule.setEnable(request.getEnable() != null ? request.getEnable() : "1");
        rule.setGroupId(request.getGroupId());
        rule.setCreateBy(operator);
        rule.setDelFlag("0");
        rule.setRemark(request.getRemark());

        ruleRepository.save(rule);

        log.info("考勤规则创建成功，ID: {}", rule.getId());
    }

    @Override
    @Transactional
    public void updateRule(AttendanceRuleRequestDTO request, String operator) {
        log.info("更新考勤规则: {}", request.getId());

        AttendanceRule rule = ruleRepository.findById(request.getId());
        if (rule == null) {
            throw new ServiceException("考勤规则不存在");
        }

        rule.setRuleName(request.getRuleName());
        rule.setWorkStartTime(request.getWorkStartTime());
        rule.setWorkEndTime(request.getWorkEndTime());
        rule.setLateAllowMinutes(request.getLateAllowMinutes());
        rule.setEarlyLeaveAllowMinutes(request.getEarlyLeaveAllowMinutes());
        rule.setEnable(request.getEnable() != null ? request.getEnable() : "1");
        rule.setGroupId(request.getGroupId());
        rule.setUpdateBy(operator);
        rule.setRemark(request.getRemark());

        ruleRepository.update(rule);

        log.info("考勤规则更新成功");
    }

    @Override
    @Transactional
    public void deleteRule(Long id) {
        log.info("删除考勤规则: {}", id);
        ruleRepository.deleteById(id);
    }

    @Override
    public List<AttendanceRule> getRuleList() {
        return ruleRepository.findAll();
    }

    @Override
    public AttendanceRule getRuleById(Long id) {
        return ruleRepository.findById(id);
    }

    @Override
    public List<AttendanceRule> getRulesByGroupId(Long groupId) {
        return ruleRepository.findByGroupId(groupId);
    }
}
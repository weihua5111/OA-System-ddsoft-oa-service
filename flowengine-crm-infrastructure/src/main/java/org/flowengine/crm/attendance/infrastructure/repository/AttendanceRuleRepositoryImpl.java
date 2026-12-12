package org.flowengine.crm.attendance.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.crm.attendance.domain.entity.AttendanceRule;
import org.flowengine.crm.attendance.domain.repository.AttendanceRuleRepository;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceRuleMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceRulePO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 考勤规则仓储实现
 */
@Repository
@RequiredArgsConstructor
public class AttendanceRuleRepositoryImpl implements AttendanceRuleRepository {

    private final AttendanceRuleMapper ruleMapper;

    @Override
    public AttendanceRule findById(Long id) {
        AttendanceRulePO po = ruleMapper.selectById(id);
        return convertToEntity(po);
    }

    @Override
    public List<AttendanceRule> findByGroupId(Long groupId) {
        LambdaQueryWrapper<AttendanceRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AttendanceRulePO::getGroupId, groupId)
               .eq(AttendanceRulePO::getDelFlag, "0");
        List<AttendanceRulePO> list = ruleMapper.selectList(wrapper);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public List<AttendanceRule> findAll() {
        LambdaQueryWrapper<AttendanceRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AttendanceRulePO::getDelFlag, "0");
        List<AttendanceRulePO> list = ruleMapper.selectList(wrapper);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public void save(AttendanceRule rule) {
        AttendanceRulePO po = convertToPO(rule);
        ruleMapper.insert(po);
        rule.setId(po.getId());
    }

    @Override
    public void update(AttendanceRule rule) {
        AttendanceRulePO po = convertToPO(rule);
        ruleMapper.updateById(po);
    }

    @Override
    public void deleteById(Long id) {
        ruleMapper.deleteById(id);
    }

    private AttendanceRule convertToEntity(AttendanceRulePO po) {
        if (po == null) {
            return null;
        }
        AttendanceRule entity = new AttendanceRule();
        entity.setId(po.getId());
        entity.setRuleName(po.getRuleName());
        entity.setWorkStartTime(po.getWorkStartTime());
        entity.setWorkEndTime(po.getWorkEndTime());
        entity.setLateAllowMinutes(po.getLateAllowMinutes());
        entity.setEarlyLeaveAllowMinutes(po.getEarlyLeaveAllowMinutes());
        entity.setEnable(po.getEnable());
        entity.setGroupId(po.getGroupId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setRemark(po.getRemark());
        return entity;
    }

    private AttendanceRulePO convertToPO(AttendanceRule entity) {
        AttendanceRulePO po = new AttendanceRulePO();
        po.setId(entity.getId());
        po.setRuleName(entity.getRuleName());
        po.setWorkStartTime(entity.getWorkStartTime());
        po.setWorkEndTime(entity.getWorkEndTime());
        po.setLateAllowMinutes(entity.getLateAllowMinutes());
        po.setEarlyLeaveAllowMinutes(entity.getEarlyLeaveAllowMinutes());
        po.setEnable(entity.getEnable());
        po.setGroupId(entity.getGroupId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setRemark(entity.getRemark());
        return po;
    }
}
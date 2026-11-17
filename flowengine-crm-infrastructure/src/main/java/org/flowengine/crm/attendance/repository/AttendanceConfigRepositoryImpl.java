package org.flowengine.crm.attendance.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.crm.attendance.domain.entity.AttendanceConfig;
import org.flowengine.crm.attendance.domain.repository.AttendanceConfigRepository;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceConfigMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceConfigPO;
import org.springframework.stereotype.Repository;

/**
 * 考勤配置仓储实现
 */
@Repository
@RequiredArgsConstructor
public class AttendanceConfigRepositoryImpl implements AttendanceConfigRepository {

    private final AttendanceConfigMapper configMapper;

    @Override
    public AttendanceConfig findConfig() {
        AttendanceConfigPO po = configMapper.findConfig();
        return convertToEntity(po);
    }

    @Override
    public void save(AttendanceConfig config) {
        AttendanceConfigPO po = convertToPO(config);
        configMapper.insert(po);
        config.setId(po.getId());
    }

    @Override
    public void update(AttendanceConfig config) {
        AttendanceConfigPO po = convertToPO(config);
        configMapper.updateById(po);
    }

    @Override
    public String getLimitEnabled() {
        String limitEnabled = configMapper.getLimitEnabled();
        return limitEnabled != null ? limitEnabled : "0";
    }

    private AttendanceConfig convertToEntity(AttendanceConfigPO po) {
        if (po == null) {
            return null;
        }
        AttendanceConfig entity = new AttendanceConfig();
        entity.setId(po.getId());
        entity.setLimitEnabled(po.getLimitEnabled());
        entity.setRemindMinutes(po.getRemindMinutes());
        entity.setRemindEnabled(po.getRemindEnabled());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    private AttendanceConfigPO convertToPO(AttendanceConfig entity) {
        AttendanceConfigPO po = new AttendanceConfigPO();
        po.setId(entity.getId());
        po.setLimitEnabled(entity.getLimitEnabled());
        po.setRemindMinutes(entity.getRemindMinutes());
        po.setRemindEnabled(entity.getRemindEnabled());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }
}
package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.CheckInConfigService;
import org.flowengine.admin.domain.model.business.entity.CheckInConfig;
import org.flowengine.admin.infrastructure.business.mapper.CheckInConfigMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 考勤配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckInConfigServiceImpl implements CheckInConfigService {

    private final CheckInConfigMapper checkInConfigMapper;

    @Override
    public List<CheckInConfig> list() {
        return checkInConfigMapper.selectAll();
    }

    @Override
    public List<CheckInConfig> listByType(String configType) {
        return checkInConfigMapper.selectByConfigType(configType);
    }

    @Override
    public List<CheckInConfig> listEnabled() {
        return checkInConfigMapper.selectEnabled();
    }

    @Override
    public CheckInConfig getById(Long id) {
        return checkInConfigMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(CheckInConfig entity) {
        if (entity.getId() != null) {
            return checkInConfigMapper.updateById(entity) > 0;
        } else {
            return checkInConfigMapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return checkInConfigMapper.deleteById(id) > 0;
    }
}

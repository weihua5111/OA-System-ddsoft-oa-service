package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.NotificationSettingService;
import org.flowengine.admin.domain.model.business.entity.NotificationSetting;
import org.flowengine.admin.infrastructure.business.mapper.NotificationSettingMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

/**
 * 通知设置应用服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationSettingServiceImpl implements NotificationSettingService {
    private final NotificationSettingMapper notificationSettingMapper;

    @Override
    public List<NotificationSetting> list() {
        return notificationSettingMapper.selectList(null);
    }

    @Override
    public List<NotificationSetting> listByConfigType(String configType) {
        return notificationSettingMapper.selectByConfigType(configType);
    }

    @Override
    public List<NotificationSetting> listEnabled() {
        return notificationSettingMapper.selectEnabled();
    }

    @Override
    public NotificationSetting getById(Long id) {
        return notificationSettingMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(NotificationSetting entity) {
        if (entity.getId() != null) {
            log.info("更新通知设置: id={}, configType={}", entity.getId(), entity.getConfigType());
            return notificationSettingMapper.updateById(entity) > 0;
        } else {
            log.info("新增通知设置: configType={}, name={}", entity.getConfigType(), entity.getConfigName());
            return notificationSettingMapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        log.info("删除通知设置: id={}", id);
        return notificationSettingMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean enable(Long id) {
        NotificationSetting entity = notificationSettingMapper.selectById(id);
        if (entity == null) return false;
        entity.setIsEnabled(NotificationSetting.ENABLED);
        log.info("启用通知设置: id={}", id);
        return notificationSettingMapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean disable(Long id) {
        NotificationSetting entity = notificationSettingMapper.selectById(id);
        if (entity == null) return false;
        entity.setIsEnabled(NotificationSetting.DISABLED);
        log.info("禁用通知设置: id={}", id);
        return notificationSettingMapper.updateById(entity) > 0;
    }
}

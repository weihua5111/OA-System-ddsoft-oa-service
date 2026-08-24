package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.DeviceLicenseService;
import org.flowengine.admin.domain.model.business.entity.DeviceLicense;
import org.flowengine.admin.infrastructure.business.mapper.DeviceLicenseMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 设备许可服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceLicenseServiceImpl implements DeviceLicenseService {

    private final DeviceLicenseMapper deviceLicenseMapper;

    @Override
    public List<DeviceLicense> list() {
        return deviceLicenseMapper.selectList(null);
    }

    @Override
    public List<DeviceLicense> listByType(String licenseType) {
        return deviceLicenseMapper.selectByLicenseType(licenseType);
    }

    @Override
    public List<DeviceLicense> listEnabled() {
        return deviceLicenseMapper.selectEnabled();
    }

    @Override
    public DeviceLicense getById(Long id) {
        return deviceLicenseMapper.selectById(id);
    }

    @Override
    public List<DeviceLicense> listByDeviceId(String deviceId) {
        return deviceLicenseMapper.selectByDeviceId(deviceId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(DeviceLicense entity) {
        if (entity.getId() != null) {
            log.info("更新设备许可, id={}, licenseType={}", entity.getId(), entity.getLicenseType());
            return deviceLicenseMapper.updateById(entity) > 0;
        } else {
            log.info("新增设备许可, licenseType={}, name={}", entity.getLicenseType(), entity.getLicenseName());
            return deviceLicenseMapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        log.info("删除设备许可, id={}", id);
        return deviceLicenseMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean enable(Long id) {
        DeviceLicense entity = deviceLicenseMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setIsEnabled(DeviceLicense.ENABLED);
        log.info("启用设备许可, id={}", id);
        return deviceLicenseMapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean disable(Long id) {
        DeviceLicense entity = deviceLicenseMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setIsEnabled(DeviceLicense.DISABLED);
        log.info("禁用设备许可, id={}", id);
        return deviceLicenseMapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean registerDevice(Long id, String deviceId, String deviceInfo) {
        DeviceLicense entity = deviceLicenseMapper.selectById(id);
        if (entity == null) {
            return false;
        }

        // 检查是否在黑名单
        if (entity.isInBlacklist(deviceId)) {
            log.warn("设备在黑名单中, deviceId={}", deviceId);
            return false;
        }

        // 检查设备数量限制
        if (entity.isOverDeviceLimit()) {
            log.warn("设备数量超过限制, id={}, maxDevices={}, currentDevices={}",
                    id, entity.getMaxDevices(), entity.getCurrentDevices());
            return false;
        }

        entity.setDeviceId(deviceId);
        entity.setDeviceInfo(deviceInfo);
        log.info("注册设备, id={}, deviceId={}", id, deviceId);
        return deviceLicenseMapper.incrementDeviceCount(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unregisterDevice(Long id, String deviceId) {
        DeviceLicense entity = deviceLicenseMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        log.info("注销设备, id={}, deviceId={}", id, deviceId);
        return deviceLicenseMapper.decrementDeviceCount(id) > 0;
    }
}

package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.DeviceLicense;

import java.util.List;

/**
 * 设备许可服务接口
 */
public interface DeviceLicenseService {

    /**
     * 获取所有许可配置
     */
    List<DeviceLicense> list();

    /**
     * 根据许可类型获取
     */
    List<DeviceLicense> listByType(String licenseType);

    /**
     * 查询已启用的许可
     */
    List<DeviceLicense> listEnabled();

    /**
     * 根据ID获取
     */
    DeviceLicense getById(Long id);

    /**
     * 根据设备ID查询
     */
    List<DeviceLicense> listByDeviceId(String deviceId);

    /**
     * 保存（新增或更新）
     */
    boolean save(DeviceLicense entity);

    /**
     * 删除
     */
    boolean deleteById(Long id);

    /**
     * 启用
     */
    boolean enable(Long id);

    /**
     * 禁用
     */
    boolean disable(Long id);

    /**
     * 设备注册
     */
    boolean registerDevice(Long id, String deviceId, String deviceInfo);

    /**
     * 设备注销
     */
    boolean unregisterDevice(Long id, String deviceId);
}

package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.DeviceLicenseService;
import org.flowengine.admin.domain.model.business.entity.DeviceLicense;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 设备许可控制器
 */
@Slf4j
@Validated
@RestController("feDeviceLicenseController")
@RequestMapping("/fe/business/device-license")
@RequiredArgsConstructor
public class DeviceLicenseController {

    private final DeviceLicenseService deviceLicenseService;

    /**
     * 获取设备许可列表
     */
    @SaCheckPermission("system:device:list")
    @GetMapping("/list")
    public R<List<DeviceLicense>> list() {
        return R.ok(deviceLicenseService.list());
    }

    /**
     * 根据许可类型获取
     */
    @SaCheckPermission("system:device:list")
    @GetMapping("/type/{licenseType}")
    public R<List<DeviceLicense>> listByType(@PathVariable String licenseType) {
        return R.ok(deviceLicenseService.listByType(licenseType));
    }

    /**
     * 查询已启用的许可
     */
    @SaCheckPermission("system:device:list")
    @GetMapping("/enabled")
    public R<List<DeviceLicense>> listEnabled() {
        return R.ok(deviceLicenseService.listEnabled());
    }

    /**
     * 根据设备ID查询
     */
    @SaCheckPermission("system:device:list")
    @GetMapping("/device/{deviceId}")
    public R<List<DeviceLicense>> listByDeviceId(@PathVariable String deviceId) {
        return R.ok(deviceLicenseService.listByDeviceId(deviceId));
    }

    /**
     * 获取设备许可详情
     */
    @SaCheckPermission("system:device:query")
    @GetMapping("/{id}")
    public R<DeviceLicense> getById(@PathVariable Long id) {
        return R.ok(deviceLicenseService.getById(id));
    }

    /**
     * 保存设备许可
     */
    @SaCheckPermission("system:device:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody DeviceLicense entity) {
        return toAjax(deviceLicenseService.save(entity));
    }

    /**
     * 更新设备许可
     */
    @SaCheckPermission("system:device:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody DeviceLicense entity) {
        return toAjax(deviceLicenseService.save(entity));
    }

    /**
     * 删除设备许可
     */
    @SaCheckPermission("system:device:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(deviceLicenseService.deleteById(id));
    }

    /**
     * 启用设备许可
     */
    @SaCheckPermission("system:device:edit")
    @PutMapping("/enable/{id}")
    public R<Void> enable(@PathVariable Long id) {
        return toAjax(deviceLicenseService.enable(id));
    }

    /**
     * 禁用设备许可
     */
    @SaCheckPermission("system:device:edit")
    @PutMapping("/disable/{id}")
    public R<Void> disable(@PathVariable Long id) {
        return toAjax(deviceLicenseService.disable(id));
    }

    /**
     * 设备注册
     */
    @SaCheckPermission("system:device:edit")
    @PostMapping("/register/{id}")
    public R<Void> registerDevice(@PathVariable Long id,
                                   @RequestParam String deviceId,
                                   @RequestParam(required = false) String deviceInfo) {
        return toAjax(deviceLicenseService.registerDevice(id, deviceId, deviceInfo));
    }

    /**
     * 设备注销
     */
    @SaCheckPermission("system:device:edit")
    @PostMapping("/unregister/{id}")
    public R<Void> unregisterDevice(@PathVariable Long id, @RequestParam String deviceId) {
        return toAjax(deviceLicenseService.unregisterDevice(id, deviceId));
    }

    /**
     * 统一响应转换
     */
    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}

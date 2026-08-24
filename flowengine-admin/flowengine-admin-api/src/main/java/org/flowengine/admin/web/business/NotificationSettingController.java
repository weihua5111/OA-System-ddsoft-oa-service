package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.NotificationSettingService;
import org.flowengine.admin.domain.model.business.entity.NotificationSetting;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/**
 * 通知设置控制器
 */
@Slf4j
@Validated
@RestController("feNotificationSettingController")
@RequestMapping("/fe/business/notification")
@RequiredArgsConstructor
public class NotificationSettingController {
    private final NotificationSettingService notificationSettingService;

    @SaCheckPermission("system:notification:list")
    @GetMapping("/list")
    public R<List<NotificationSetting>> list() {
        return R.ok(notificationSettingService.list());
    }

    @SaCheckPermission("system:notification:list")
    @GetMapping("/type/{configType}")
    public R<List<NotificationSetting>> listByConfigType(@PathVariable String configType) {
        return R.ok(notificationSettingService.listByConfigType(configType));
    }

    @SaCheckPermission("system:notification:list")
    @GetMapping("/enabled")
    public R<List<NotificationSetting>> listEnabled() {
        return R.ok(notificationSettingService.listEnabled());
    }

    @SaCheckPermission("system:notification:query")
    @GetMapping("/{id}")
    public R<NotificationSetting> getById(@PathVariable Long id) {
        return R.ok(notificationSettingService.getById(id));
    }

    @SaCheckPermission("system:notification:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody NotificationSetting entity) {
        return toAjax(notificationSettingService.save(entity));
    }

    @SaCheckPermission("system:notification:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody NotificationSetting entity) {
        return toAjax(notificationSettingService.save(entity));
    }

    @SaCheckPermission("system:notification:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(notificationSettingService.deleteById(id));
    }

    @SaCheckPermission("system:notification:edit")
    @PutMapping("/enable/{id}")
    public R<Void> enable(@PathVariable Long id) {
        return toAjax(notificationSettingService.enable(id));
    }

    @SaCheckPermission("system:notification:edit")
    @PutMapping("/disable/{id}")
    public R<Void> disable(@PathVariable Long id) {
        return toAjax(notificationSettingService.disable(id));
    }

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}

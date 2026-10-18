package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.admin.application.service.AdminMarketAppSettingsApplicationService;
import org.flowengine.admin.domain.entity.AdminMarketAppSettings;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController("feAdminMarketAppSettingsController")
@RequiredArgsConstructor
@RequestMapping("/fe/admin/marketAppSettings")
public class AdminMarketAppSettingsController {

    private final AdminMarketAppSettingsApplicationService marketAppSettingsService;

    @GetMapping("/list")
    public R<List<AdminMarketAppSettings>> list(@RequestParam(required = false) String name) {
        try {
            return R.ok(marketAppSettingsService.list(name));
        } catch (Exception e) {
            log.error("查询应用市场设置列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/detail/{id}")
    public R<AdminMarketAppSettings> detail(@PathVariable String id) {
        try {
            AdminMarketAppSettings settings = marketAppSettingsService.getById(id);
            if (settings == null) {
                return R.fail("记录不存在");
            }
            return R.ok(settings);
        } catch (Exception e) {
            log.error("查询应用市场设置详情失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @PostMapping
    @SaCheckPermission("system:marketAppSettings:edit")
    public R<Void> save(@RequestBody AdminMarketAppSettings settings) {
        try {
            String userId = LoginHelper.getUserIdStr();
            marketAppSettingsService.save(settings, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存应用市场设置失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    @SaCheckPermission("system:marketAppSettings:remove")
    public R<Void> delete(@PathVariable String id) {
        try {
            if (!marketAppSettingsService.delete(id)) {
                return R.fail("记录不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除应用市场设置失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }
}

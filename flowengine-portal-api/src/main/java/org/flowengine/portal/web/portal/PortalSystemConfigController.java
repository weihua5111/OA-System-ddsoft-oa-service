package org.flowengine.portal.web.portal;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.portal.application.portal.service.PortalSystemConfigApplicationService;
import org.flowengine.portal.domain.model.entity.PortalSystemConfig;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/portal/systemConfig")
@SaCheckLogin
public class PortalSystemConfigController {

    private final PortalSystemConfigApplicationService configService;

    @GetMapping("/list")
    public R<List<PortalSystemConfig>> list() {
        try {
            return R.ok(configService.list());
        } catch (Exception e) {
            log.error("Query system config list failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    @GetMapping("/detail/{id}")
    public R<PortalSystemConfig> detail(@PathVariable String id) {
        try {
            PortalSystemConfig config = configService.getById(id);
            if (config == null) {
                return R.fail("Record not found");
            }
            return R.ok(config);
        } catch (Exception e) {
            log.error("Query system config detail failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    @GetMapping("/byType/{configType}")
    public R<List<PortalSystemConfig>> byType(@PathVariable String configType) {
        try {
            return R.ok(configService.findByType(configType));
        } catch (Exception e) {
            log.error("Query system config by type failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    // R2-F-14：全局门户配置写操作无已注册权限点，按规范用管理员内联守卫
    @PostMapping
    public R<Void> save(@RequestBody PortalSystemConfig config) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护门户系统配置");
            }
            configService.save(config);
            return R.ok();
        } catch (Exception e) {
            log.error("Save system config failed", e);
            return R.fail("Save failed: " + e.getMessage());
        }
    }

    @PutMapping
    public R<Void> update(@RequestBody PortalSystemConfig config) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护门户系统配置");
            }
            configService.update(config);
            return R.ok();
        } catch (Exception e) {
            log.error("Update system config failed", e);
            return R.fail("Update failed: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护门户系统配置");
            }
            configService.delete(id);
            return R.ok();
        } catch (Exception e) {
            log.error("Delete system config failed", e);
            return R.fail("Delete failed: " + e.getMessage());
        }
    }
}

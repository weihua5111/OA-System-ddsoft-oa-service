package org.flowengine.portal.web.portal;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.portal.application.portal.service.PortalThemeOptionApplicationService;
import org.flowengine.portal.domain.model.entity.PortalThemeOption;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/portal/themeOption")
@SaCheckLogin
public class PortalThemeOptionController {

    private final PortalThemeOptionApplicationService themeService;

    @GetMapping("/list")
    public R<List<PortalThemeOption>> list() {
        try {
            return R.ok(themeService.list());
        } catch (Exception e) {
            log.error("Query theme option list failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    @GetMapping("/detail/{id}")
    public R<PortalThemeOption> detail(@PathVariable String id) {
        try {
            PortalThemeOption theme = themeService.getById(id);
            if (theme == null) {
                return R.fail("Record not found");
            }
            return R.ok(theme);
        } catch (Exception e) {
            log.error("Query theme option detail failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    // R2-F-14：全局门户主题写操作无已注册权限点，按规范用管理员内联守卫
    @PostMapping
    public R<Void> save(@RequestBody PortalThemeOption theme) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护门户主题配置");
            }
            themeService.save(theme);
            return R.ok();
        } catch (Exception e) {
            log.error("Save theme option failed", e);
            return R.fail("Save failed: " + e.getMessage());
        }
    }

    @PutMapping
    public R<Void> update(@RequestBody PortalThemeOption theme) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护门户主题配置");
            }
            themeService.update(theme);
            return R.ok();
        } catch (Exception e) {
            log.error("Update theme option failed", e);
            return R.fail("Update failed: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护门户主题配置");
            }
            themeService.delete(id);
            return R.ok();
        } catch (Exception e) {
            log.error("Delete theme option failed", e);
            return R.fail("Delete failed: " + e.getMessage());
        }
    }
}

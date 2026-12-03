package org.flowengine.portal.web.portal;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.portal.application.portal.service.PortalAtlasApplicationService;
import org.flowengine.portal.domain.model.entity.PortalAtlas;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/portal/atlas")
@SaCheckLogin
public class PortalAtlasController {

    private final PortalAtlasApplicationService atlasService;

    @GetMapping("/list")
    public R<List<PortalAtlas>> list() {
        try {
            return R.ok(atlasService.list());
        } catch (Exception e) {
            log.error("Query atlas list failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    @GetMapping("/detail/{id}")
    public R<PortalAtlas> detail(@PathVariable String id) {
        try {
            PortalAtlas atlas = atlasService.getById(id);
            if (atlas == null) {
                return R.fail("Record not found");
            }
            return R.ok(atlas);
        } catch (Exception e) {
            log.error("Query atlas detail failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    // R2-F-14：全局门户配置写操作无已注册权限点，按规范用管理员内联守卫
    @PostMapping
    public R<Void> save(@RequestBody PortalAtlas atlas) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护门户地图配置");
            }
            atlasService.save(atlas);
            return R.ok();
        } catch (Exception e) {
            log.error("Save atlas failed", e);
            return R.fail("Save failed: " + e.getMessage());
        }
    }

    @PutMapping
    public R<Void> update(@RequestBody PortalAtlas atlas) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护门户地图配置");
            }
            atlasService.update(atlas);
            return R.ok();
        } catch (Exception e) {
            log.error("Update atlas failed", e);
            return R.fail("Update failed: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护门户地图配置");
            }
            atlasService.delete(id);
            return R.ok();
        } catch (Exception e) {
            log.error("Delete atlas failed", e);
            return R.fail("Delete failed: " + e.getMessage());
        }
    }
}

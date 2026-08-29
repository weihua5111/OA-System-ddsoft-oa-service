package org.flowengine.portal.web.portal;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.portal.application.portal.service.PortalIconApplicationService;
import org.flowengine.portal.domain.model.entity.PortalIcon;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/portal/icon")
public class PortalIconController {

    private final PortalIconApplicationService iconService;

    @GetMapping("/list")
    public R<List<PortalIcon>> list(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String isFavorite) {
        try {
            return R.ok(iconService.list(name, type, isFavorite));
        } catch (Exception e) {
            log.error("Query icon list failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    @GetMapping("/detail/{id}")
    public R<PortalIcon> detail(@PathVariable String id) {
        try {
            PortalIcon icon = iconService.getById(id);
            if (icon == null) {
                return R.fail("Record not found");
            }
            return R.ok(icon);
        } catch (Exception e) {
            log.error("Query icon detail failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    @PostMapping
    public R<Void> save(@RequestBody PortalIcon icon) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            iconService.save(icon, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("Save icon failed", e);
            return R.fail("Save failed: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            if (!iconService.delete(id)) {
                return R.fail("Record not found");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("Delete icon failed", e);
            return R.fail("Delete failed: " + e.getMessage());
        }
    }
}

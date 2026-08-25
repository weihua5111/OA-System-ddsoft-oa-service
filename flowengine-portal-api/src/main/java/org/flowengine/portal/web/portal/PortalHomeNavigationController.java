package org.flowengine.portal.web.portal;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.portal.application.portal.service.PortalHomeNavigationApplicationService;
import org.flowengine.portal.domain.model.entity.PortalHomeNavigation;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/portal/homeNavigation")
public class PortalHomeNavigationController {

    private final PortalHomeNavigationApplicationService navService;

    @GetMapping("/list")
    public R<List<PortalHomeNavigation>> list() {
        try {
            return R.ok(navService.list());
        } catch (Exception e) {
            log.error("Query navigation list failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    @GetMapping("/detail/{id}")
    public R<PortalHomeNavigation> detail(@PathVariable String id) {
        try {
            PortalHomeNavigation nav = navService.getById(id);
            if (nav == null) {
                return R.fail("Record not found");
            }
            return R.ok(nav);
        } catch (Exception e) {
            log.error("Query navigation detail failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    @PostMapping
    public R<Void> save(@RequestBody PortalHomeNavigation nav) {
        try {
            navService.save(nav);
            return R.ok();
        } catch (Exception e) {
            log.error("Save navigation failed", e);
            return R.fail("Save failed: " + e.getMessage());
        }
    }

    @PutMapping
    public R<Void> update(@RequestBody PortalHomeNavigation nav) {
        try {
            navService.update(nav);
            return R.ok();
        } catch (Exception e) {
            log.error("Update navigation failed", e);
            return R.fail("Update failed: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            navService.delete(id);
            return R.ok();
        } catch (Exception e) {
            log.error("Delete navigation failed", e);
            return R.fail("Delete failed: " + e.getMessage());
        }
    }
}

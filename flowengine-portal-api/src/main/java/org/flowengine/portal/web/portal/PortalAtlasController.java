package org.flowengine.portal.web.portal;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.portal.application.portal.service.PortalAtlasApplicationService;
import org.flowengine.portal.domain.model.entity.PortalAtlas;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/portal/atlas")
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

    @PostMapping
    public R<Void> save(@RequestBody PortalAtlas atlas) {
        try {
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
            atlasService.delete(id);
            return R.ok();
        } catch (Exception e) {
            log.error("Delete atlas failed", e);
            return R.fail("Delete failed: " + e.getMessage());
        }
    }
}

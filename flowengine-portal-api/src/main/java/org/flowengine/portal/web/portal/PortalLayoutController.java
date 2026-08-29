package org.flowengine.portal.web.portal;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.portal.application.portal.service.PortalUserLayoutApplicationService;
import org.flowengine.portal.domain.dto.PortalUserLayoutSaveDTO;
import org.flowengine.portal.domain.vo.HomePanelDataVO;
import org.flowengine.portal.domain.vo.PortalUserLayoutVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 用户面板布局接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/portal/layout")
public class PortalLayoutController {

    private final PortalUserLayoutApplicationService layoutService;

    /**
     * 获取用户首页面板数据
     */
    @GetMapping("/home")
    public R<HomePanelDataVO> getHomePanelData(
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "home") String layoutType) {
        try {
            return R.ok(layoutService.getHomePanelData(userId, layoutType));
        } catch (Exception e) {
            log.error("Get home panel data failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    /**
     * 查询用户所有布局
     */
    @GetMapping("/list")
    public R<List<PortalUserLayoutVO>> list(@RequestParam Long userId) {
        try {
            return R.ok(layoutService.listByUser(userId));
        } catch (Exception e) {
            log.error("Query layouts failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    /**
     * 根据ID查询
     */
    @GetMapping("/detail/{id}")
    public R<PortalUserLayoutVO> detail(@PathVariable String id) {
        try {
            PortalUserLayoutVO layout = layoutService.getById(id);
            if (layout == null) {
                return R.fail("Layout not found");
            }
            return R.ok(layout);
        } catch (Exception e) {
            log.error("Query layout detail failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    /**
     * 保存布局
     */
    @PostMapping
    public R<Void> save(@Valid @RequestBody PortalUserLayoutSaveDTO dto) {
        try {
            layoutService.save(dto);
            return R.ok();
        } catch (Exception e) {
            log.error("Save layout failed", e);
            return R.fail("Save failed: " + e.getMessage());
        }
    }

    /**
     * 快速保存布局配置（仅保存面板列表JSON）
     */
    @PutMapping("/config")
    public R<Void> saveLayoutConfig(
            @RequestParam Long userId,
            @RequestParam(defaultValue = "home") String layoutType,
            @RequestBody String layoutConfig) {
        try {
            layoutService.saveLayoutConfig(userId, layoutType, layoutConfig);
            return R.ok();
        } catch (Exception e) {
            log.error("Save layout config failed", e);
            return R.fail("Save failed: " + e.getMessage());
        }
    }

    /**
     * 删除布局
     */
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            layoutService.delete(id);
            return R.ok();
        } catch (Exception e) {
            log.error("Delete layout failed", e);
            return R.fail("Delete failed: " + e.getMessage());
        }
    }

    /**
     * 设置默认布局
     */
    @PutMapping("/default/{id}")
    public R<Void> setDefault(
            @PathVariable String id,
            @RequestParam Long userId,
            @RequestParam(defaultValue = "home") String layoutType) {
        try {
            layoutService.setDefault(id, userId, layoutType);
            return R.ok();
        } catch (Exception e) {
            log.error("Set default layout failed", e);
            return R.fail("Set failed: " + e.getMessage());
        }
    }

    /**
     * 初始化用户默认布局
     */
    @PostMapping("/init")
    public R<Void> initUserLayout(@RequestParam Long userId) {
        try {
            layoutService.initUserLayout(userId);
            return R.ok();
        } catch (Exception e) {
            log.error("Init user layout failed", e);
            return R.fail("Init failed: " + e.getMessage());
        }
    }
}

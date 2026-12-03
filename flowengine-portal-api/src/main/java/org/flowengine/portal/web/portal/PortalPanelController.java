package org.flowengine.portal.web.portal;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.portal.application.portal.service.PortalPanelApplicationService;
import org.flowengine.portal.domain.dto.PortalPanelSaveDTO;
import org.flowengine.portal.domain.vo.PortalPanelVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 门户面板配置接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/portal/panel")
@SaCheckLogin
public class PortalPanelController {

    private final PortalPanelApplicationService panelService;

    /**
     * 查询所有启用的面板
     */
    @GetMapping("/list/enabled")
    public R<List<PortalPanelVO>> listEnabled() {
        try {
            return R.ok(panelService.listEnabled());
        } catch (Exception e) {
            log.error("Query enabled panels failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    /**
     * 查询所有面板
     */
    @GetMapping("/list")
    public R<List<PortalPanelVO>> list() {
        try {
            return R.ok(panelService.listAll());
        } catch (Exception e) {
            log.error("Query all panels failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    /**
     * 根据分类查询面板
     */
    @GetMapping("/list/category/{category}")
    public R<List<PortalPanelVO>> listByCategory(@PathVariable String category) {
        try {
            return R.ok(panelService.listByCategory(category));
        } catch (Exception e) {
            log.error("Query panels by category failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    /**
     * 根据编码查询面板
     */
    @GetMapping("/code/{panelCode}")
    public R<PortalPanelVO> getByCode(@PathVariable String panelCode) {
        try {
            PortalPanelVO panel = panelService.getByCode(panelCode);
            if (panel == null) {
                return R.fail("Panel not found");
            }
            return R.ok(panel);
        } catch (Exception e) {
            log.error("Query panel by code failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    /**
     * 根据ID查询
     */
    @GetMapping("/detail/{id}")
    public R<PortalPanelVO> detail(@PathVariable String id) {
        try {
            PortalPanelVO panel = panelService.getById(id);
            if (panel == null) {
                return R.fail("Panel not found");
            }
            return R.ok(panel);
        } catch (Exception e) {
            log.error("Query panel detail failed", e);
            return R.fail("Query failed: " + e.getMessage());
        }
    }

    /**
     * 保存面板
     */
    // R2-F-14：全局门户面板写操作无已注册权限点，按规范用管理员内联守卫
    @PostMapping
    public R<Void> save(@Valid @RequestBody PortalPanelSaveDTO dto) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护门户面板");
            }
            panelService.save(dto);
            return R.ok();
        } catch (Exception e) {
            log.error("Save panel failed", e);
            return R.fail("Save failed: " + e.getMessage());
        }
    }

    /**
     * 删除面板
     */
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护门户面板");
            }
            panelService.delete(id);
            return R.ok();
        } catch (Exception e) {
            log.error("Delete panel failed", e);
            return R.fail("Delete failed: " + e.getMessage());
        }
    }

    /**
     * 更新面板状态
     */
    @PutMapping("/status/{id}")
    public R<Void> updateStatus(@PathVariable String id, @RequestParam String status) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护门户面板");
            }
            panelService.updateStatus(id, status);
            return R.ok();
        } catch (Exception e) {
            log.error("Update panel status failed", e);
            return R.fail("Update failed: " + e.getMessage());
        }
    }

    /**
     * 初始化默认面板
     */
    @PostMapping("/init")
    public R<Void> initDefaultPanels() {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可初始化门户面板");
            }
            panelService.initDefaultPanels();
            return R.ok();
        } catch (Exception e) {
            log.error("Init default panels failed", e);
            return R.fail("Init failed: " + e.getMessage());
        }
    }
}

package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.admin.application.service.AdminPanelManagementApplicationService;
import org.flowengine.admin.domain.entity.AdminPanelManagement;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController("feAdminPanelManagementController")
@RequiredArgsConstructor
@RequestMapping("/fe/admin/panelManagement")
public class AdminPanelManagementController {

    private final AdminPanelManagementApplicationService panelManagementService;

    @GetMapping("/list")
    public R<List<AdminPanelManagement>> list(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String userName) {
        try {
            return R.ok(panelManagementService.list(name, type, userName));
        } catch (Exception e) {
            log.error("查询面板列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/detail/{id}")
    public R<AdminPanelManagement> detail(@PathVariable String id) {
        try {
            AdminPanelManagement panel = panelManagementService.getById(id);
            if (panel == null) {
                return R.fail("记录不存在");
            }
            return R.ok(panel);
        } catch (Exception e) {
            log.error("查询面板详情失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @PostMapping
    @SaCheckPermission("system:panelManagement:edit")
    public R<Void> save(@RequestBody AdminPanelManagement panel) {
        try {
            String userId = LoginHelper.getUserIdStr();
            panelManagementService.save(panel, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存面板失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    @SaCheckPermission("system:panelManagement:remove")
    public R<Void> delete(@PathVariable String id) {
        try {
            if (!panelManagementService.delete(id)) {
                return R.fail("记录不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除面板失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }
}

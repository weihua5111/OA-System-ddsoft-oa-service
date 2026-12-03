package org.flowengine.tool.web.tool;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.tool.application.tool.service.ToolTabsApplicationService;
import org.flowengine.tool.domain.model.tool.entity.ToolTabs;
import org.flowengine.tool.domain.model.tool.entity.ToolTabsChild;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 选项卡 Controller
 * 迁移自 jeespring-framework/tabs/TabsController.java
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/tool/tabs")
@SaCheckLogin
public class ToolTabsController {

    private final ToolTabsApplicationService tabsService;

    /**
     * 查询选项卡列表
     */
    @GetMapping("/list")
    public R<List<ToolTabs>> list(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String classification) {
        try {
            return R.ok(tabsService.list(type, classification));
        } catch (Exception e) {
            log.error("查询选项卡列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 查询选项卡详情
     */
    @GetMapping("/detail/{id}")
    public R<ToolTabs> detail(@PathVariable String id) {
        try {
            ToolTabs tabs = tabsService.getById(id);
            if (tabs == null) {
                return R.fail("记录不存在");
            }
            return R.ok(tabs);
        } catch (Exception e) {
            log.error("查询选项卡详情失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 新增/更新选项卡
     */
    @PostMapping
    public R<Void> save(@RequestBody ToolTabs tabs) {
        try {
            String userId = LoginHelper.getUserIdStr();
            tabsService.save(tabs, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存选项卡失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除选项卡
     */
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            // R2-F-16：个人偏好记录删除校验归属（createBy = 登录人），管理员放行
            ToolTabs existing = tabsService.getById(id);
            if (existing == null) {
                return R.fail("记录不存在");
            }
            if (!LoginHelper.isAdmin() && !LoginHelper.getUserIdStr().equals(existing.getCreateBy())) {
                return R.fail("无权删除他人选项卡配置");
            }
            if (!tabsService.delete(id)) {
                return R.fail("记录不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除选项卡失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 查询子项列表
     */
    @GetMapping("/children")
    public R<List<ToolTabsChild>> listChildren(@RequestParam String tabsId) {
        try {
            return R.ok(tabsService.listChildren(tabsId));
        } catch (Exception e) {
            log.error("查询子项列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 新增/更新子项
     */
    @PostMapping("/children")
    public R<Void> saveChild(@RequestBody ToolTabsChild child) {
        try {
            String userId = LoginHelper.getUserIdStr();
            tabsService.saveChild(child, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存子项失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除子项
     */
    @DeleteMapping("/children/{id}")
    public R<Void> deleteChild(@PathVariable String id) {
        try {
            // R2-F-16：子项删除归属校验在服务层（见 ToolTabsApplicationService.deleteChild）
            if (!tabsService.deleteChild(id)) {
                return R.fail("记录不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除子项失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }
}

package org.flowengine.tool.web.tool;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.tool.application.tool.service.ToolCatalogueApplicationService;
import org.flowengine.tool.domain.model.tool.entity.ToolCatalogue;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 目录 Controller
 * 迁移自 jeespring-framework/catalogue/CatalogueController.java
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/tool/catalogue")
@SaCheckLogin
public class ToolCatalogueController {

    private final ToolCatalogueApplicationService catalogueService;

    /**
     * 查询目录列表
     */
    @GetMapping("/list")
    public R<List<ToolCatalogue>> list(
            @RequestParam(required = false) String parentId,
            @RequestParam(required = false) String type) {
        try {
            return R.ok(catalogueService.list(parentId, type));
        } catch (Exception e) {
            log.error("查询目录列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 查询目录树
     */
    @GetMapping("/tree")
    public R<List<ToolCatalogue>> tree(@RequestParam(required = false) String type) {
        try {
            return R.ok(catalogueService.tree(type));
        } catch (Exception e) {
            log.error("查询目录树失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 查询目录详情
     */
    @GetMapping("/detail/{id}")
    public R<ToolCatalogue> detail(@PathVariable String id) {
        try {
            ToolCatalogue catalogue = catalogueService.getById(id);
            if (catalogue == null) {
                return R.fail("记录不存在");
            }
            return R.ok(catalogue);
        } catch (Exception e) {
            log.error("查询目录详情失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 新增/更新目录
     */
    // R2-F-16：共享工具箱目录写操作无已注册权限点，按规范用管理员内联守卫
    @PostMapping
    public R<Void> save(@RequestBody ToolCatalogue catalogue) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护工具箱共享目录");
            }
            String userId = LoginHelper.getUserIdStr();
            catalogueService.save(catalogue, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存目录失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除目录
     */
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护工具箱共享目录");
            }
            if (!catalogueService.delete(id)) {
                return R.fail("记录不存在或存在子目录");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除目录失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }
}

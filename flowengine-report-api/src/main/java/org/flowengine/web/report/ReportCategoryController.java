package org.flowengine.web.report;

import cn.dev33.satoken.stp.StpUtil;
import org.flowengine.common.satoken.utils.LoginHelper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.report.dto.ReportCategoryRequestDTO;
import org.flowengine.application.report.dto.ReportCategoryResponseDTO;
import org.flowengine.application.report.service.ReportCategoryApplicationService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 报表分类控制器
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/report/category")
@Tag(name = "报表分类管理", description = "报表分类管理接口")
@SaCheckLogin
public class ReportCategoryController {

    private final ReportCategoryApplicationService reportCategoryApplicationService;

    /**
     * 创建分类
     */
    // R2-F-13：共享报表分类树写操作无已注册权限点，按规范用管理员内联守卫
    @PostMapping
    @Operation(summary = "创建分类", description = "创建一个新的报表分类")
    public R<ReportCategoryResponseDTO> createCategory(@Validated @RequestBody ReportCategoryRequestDTO request) {
        if (!LoginHelper.isAdmin()) {
            return R.fail("仅管理员可维护报表分类");
        }
        Long userId = getCurrentUserId();
        ReportCategoryResponseDTO result = reportCategoryApplicationService.createCategory(request, userId);
        return R.ok(result);
    }

    /**
     * 更新分类
     */
    @PutMapping("/{categoryId}")
    @Operation(summary = "更新分类", description = "更新分类信息")
    public R<ReportCategoryResponseDTO> updateCategory(
            @Parameter(description = "分类ID") @PathVariable Long categoryId,
            @Validated @RequestBody ReportCategoryRequestDTO request) {
        if (!LoginHelper.isAdmin()) {
            return R.fail("仅管理员可维护报表分类");
        }
        request.setCategoryId(categoryId);
        Long userId = getCurrentUserId();
        ReportCategoryResponseDTO result = reportCategoryApplicationService.updateCategory(request, userId);
        return R.ok(result);
    }

    /**
     * 查询分类详情
     */
    @GetMapping("/{categoryId}")
    @Operation(summary = "查询分类详情", description = "根据ID查询分类详情")
    public R<ReportCategoryResponseDTO> getById(
            @Parameter(description = "分类ID") @PathVariable Long categoryId) {
        ReportCategoryResponseDTO result = reportCategoryApplicationService.getById(categoryId);
        return R.ok(result);
    }

    /**
     * 获取分类树
     */
    @GetMapping("/tree")
    @Operation(summary = "获取分类树", description = "获取完整的分类树结构")
    public R<List<ReportCategoryResponseDTO>> getCategoryTree() {
        List<ReportCategoryResponseDTO> result = reportCategoryApplicationService.getCategoryTree();
        return R.ok(result);
    }

    /**
     * 获取顶级分类列表
     */
    @GetMapping("/root")
    @Operation(summary = "获取顶级分类", description = "获取所有顶级分类")
    public R<List<ReportCategoryResponseDTO>> getRootCategories() {
        List<ReportCategoryResponseDTO> result = reportCategoryApplicationService.getRootCategories();
        return R.ok(result);
    }

    /**
     * 获取子分类列表
     */
    @GetMapping("/{parentId}/children")
    @Operation(summary = "获取子分类", description = "获取指定分类的子分类")
    public R<List<ReportCategoryResponseDTO>> getChildren(
            @Parameter(description = "父分类ID") @PathVariable Long parentId) {
        List<ReportCategoryResponseDTO> result = reportCategoryApplicationService.getChildren(parentId);
        return R.ok(result);
    }

    /**
     * 删除分类
     */
    @DeleteMapping("/{categoryId}")
    @Operation(summary = "删除分类", description = "删除分类")
    public R<Boolean> deleteCategory(
            @Parameter(description = "分类ID") @PathVariable Long categoryId) {
        if (!LoginHelper.isAdmin()) {
            return R.fail("仅管理员可删除报表分类");
        }
        boolean result = reportCategoryApplicationService.deleteCategory(categoryId);
        return R.ok(result);
    }

    /**
     * 移动分类
     */
    @PutMapping("/{categoryId}/move")
    @Operation(summary = "移动分类", description = "将分类移动到新的父分类下")
    public R<ReportCategoryResponseDTO> moveCategory(
            @Parameter(description = "分类ID") @PathVariable Long categoryId,
            @Parameter(description = "新父分类ID") @RequestParam(required = false) Long newParentId) {
        if (!LoginHelper.isAdmin()) {
            return R.fail("仅管理员可移动报表分类");
        }
        ReportCategoryResponseDTO result = reportCategoryApplicationService.moveCategory(categoryId, newParentId);
        return R.ok(result);
    }

    /**
     * 检查分类名称是否存在
     */
    @GetMapping("/check/name")
    @Operation(summary = "检查分类名称", description = "检查分类名称是否已存在")
    public R<Boolean> checkCategoryName(
            @Parameter(description = "分类名称") @RequestParam String categoryName,
            @Parameter(description = "父分类ID") @RequestParam(required = false) Long parentId,
            @Parameter(description = "排除的分类ID") @RequestParam(required = false) Long excludeId) {
        boolean result = reportCategoryApplicationService.existsByName(categoryName, parentId, excludeId);
        return R.ok(result);
    }

    /**
     * 获取当前登录用户ID
     */
    private Long getCurrentUserId() {
        try {
            return Long.valueOf(StpUtil.getLoginId().toString());
        } catch (Exception e) {
            return 1L;
        }
    }
}
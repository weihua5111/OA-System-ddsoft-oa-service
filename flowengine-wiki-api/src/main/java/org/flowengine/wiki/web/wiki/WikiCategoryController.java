package org.flowengine.wiki.web.wiki;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.wiki.application.wiki.dto.WikiCategoryCreateDTO;
import org.flowengine.wiki.application.wiki.dto.WikiCategoryUpdateDTO;
import org.flowengine.wiki.application.wiki.service.WikiCategoryService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 词条分类管理接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/wiki/category")
@Tag(name = "分类管理", description = "词条分类CRUD操作接口")
public class WikiCategoryController {

    private final WikiCategoryService categoryService;

    @GetMapping("/list")
    @Operation(summary = "获取所有分类", description = "获取所有启用的分类列表")
    public R<List<Map<String, Object>>> list() {
        return R.ok(categoryService.getAllCategories());
    }

    @GetMapping("/tree")
    @Operation(summary = "获取分类树", description = "获取树形结构的分类列表")
    public R<List<Map<String, Object>>> tree() {
        return R.ok(categoryService.getCategoryTree());
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取分类详情", description = "根据ID获取分类详情")
    public R<Map<String, Object>> detail(@PathVariable Long id) {
        return R.ok(categoryService.getCategoryDetail(id));
    }

    // R2-F-18：共享词条分类树写操作无已注册权限点，按规范用管理员内联守卫
    @SaCheckPermission("wiki:category:edit")
    @PostMapping
    @Operation(summary = "创建分类", description = "创建新分类")
    public R<Long> create(@Valid @RequestBody WikiCategoryCreateDTO dto) {
        if (!LoginHelper.isAdmin()) {
            return R.fail("仅管理员可维护词条分类");
        }
        Long categoryId = categoryService.createCategory(dto);
        return R.ok(categoryId);
    }

    @SaCheckPermission("wiki:category:edit")
    @PutMapping
    @Operation(summary = "更新分类", description = "更新分类信息")
    public R<Void> update(@Valid @RequestBody WikiCategoryUpdateDTO dto) {
        if (!LoginHelper.isAdmin()) {
            return R.fail("仅管理员可维护词条分类");
        }
        boolean success = categoryService.updateCategory(dto);
        return success ? R.ok() : R.fail("更新失败");
    }

    @SaCheckPermission("wiki:category:edit")
    @DeleteMapping("/{id}")
    @Operation(summary = "删除分类", description = "删除分类")
    public R<Void> delete(@PathVariable Long id) {
        if (!LoginHelper.isAdmin()) {
            return R.fail("仅管理员可维护词条分类");
        }
        boolean success = categoryService.deleteCategory(id);
        return success ? R.ok() : R.fail("删除失败");
    }

    @GetMapping("/hot")
    @Operation(summary = "获取热门分类", description = "获取词条数量最多的分类")
    public R<List<Map<String, Object>>> hot(
            @Parameter(description = "返回数量") @RequestParam(defaultValue = "10") int limit) {
        return R.ok(categoryService.getHotCategories(limit));
    }
}

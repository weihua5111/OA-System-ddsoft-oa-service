package org.flowengine.app.web.controller.newtab;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.NewtabCategoryBo;
import org.flowengine.app.web.domain.vo.NewtabCategoryVo;
import org.flowengine.app.web.service.INewtabCategoryService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 新标签页分类管理
 *
 */
@Slf4j
@Tag(name = "新标签页分类管理", description = "分类管理：创建、更新、删除、查询、排序")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/newtab/category")
public class NewtabCategoryController {

    private final INewtabCategoryService categoryService;

    /**
     * 全局目录写/删为管理操作：模块内无已注册的权限点，沿用 LoginHelper 管理员判定口径。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "创建分类", description = "创建新的分类")
    public R<Long> create(@Validated @RequestBody NewtabCategoryBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护分类目录");
        }
        Long id = categoryService.createCategory(bo);
        return R.ok("创建成功", id);
    }

    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新分类", description = "更新分类信息")
    public R<Void> update(@Validated @RequestBody NewtabCategoryBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护分类目录");
        }
        boolean result = categoryService.updateCategory(bo);
        return result ? R.ok("success") : R.fail("更新失败");
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除分类", description = "删除指定分类")
    public R<Void> delete(@Parameter(description = "分类ID") @RequestParam Long id) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护分类目录");
        }
        try {
            boolean result = categoryService.deleteCategory(id);
            return result ? R.ok("success") : R.fail("删除失败");
        } catch (RuntimeException e) {
            return R.fail(e.getMessage());
        }
    }

    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "获取分类详情", description = "根据ID获取分类详情")
    public R<NewtabCategoryVo> get(@Parameter(description = "分类ID") @RequestParam Long id) {
        NewtabCategoryVo vo = categoryService.getCategoryById(id);
        return vo != null ? R.ok(vo) : R.fail("分类不存在");
    }

    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询分类", description = "分页查询分类列表")
    public R<PageResult<NewtabCategoryVo>> page(NewtabCategoryBo bo) {
        List<NewtabCategoryVo> list = categoryService.queryPage(bo);
        PageResult<NewtabCategoryVo> pageResult = new PageResult<>();
        pageResult.setList(list);
        pageResult.setTotal((long) list.size());
        int pageNum = bo.getPageNum() != null ? bo.getPageNum() : 1;
        int pageSize = bo.getPageSize() != null ? bo.getPageSize() : 20;
        pageResult.setPageNo(pageNum);
        pageResult.setPageSize(pageSize);
        return R.ok(pageResult);
    }

    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取分类列表", description = "获取所有分类列表")
    public R<List<NewtabCategoryVo>> list() {
        List<NewtabCategoryVo> list = categoryService.queryList();
        return R.ok(list);
    }

    @SaCheckLogin
    @GetMapping("/tree")
    @Operation(summary = "获取分类树", description = "获取分类树形结构")
    public R<List<NewtabCategoryVo>> tree() {
        List<NewtabCategoryVo> tree = categoryService.getTreeList();
        return R.ok(tree);
    }

    @SaCheckLogin
    @PutMapping("/update-sort")
    @Operation(summary = "更新分类排序", description = "更新分类排序")
    public R<Void> updateSort(@RequestBody List<Long> categoryIds) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护分类目录");
        }
        boolean result = categoryService.updateSort(categoryIds);
        return result ? R.ok("success") : R.fail("更新排序失败");
    }
}

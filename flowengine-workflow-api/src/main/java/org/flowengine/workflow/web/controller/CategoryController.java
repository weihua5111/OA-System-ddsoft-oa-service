package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.CategoryApplicationService;
import org.flowengine.workflow.application.workflow.vo.CategoryVO;
import org.flowengine.common.result.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 流程分类控制器 - 对应 flowsvc 的 ProcateController
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/category")
@Tag(name = "流程分类管理", description = "流程分类相关接口")
public class CategoryController {

    private final CategoryApplicationService categoryApplicationService;

    @GetMapping("/tree")
    @Operation(summary = "获取分类树", description = "获取完整的流程分类树结构")
    public R<List<Map<String, Object>>> getCategoryTree() {
        List<Map<String, Object>> tree = categoryApplicationService.getCategoryTree();
        return R.ok(normalizeTreeData(tree));
    }

    @GetMapping("/instTree")
    @Operation(summary = "获取实例分类树", description = "获取带待办/已办数量的实例分类树")
    public R<List<Map<String, Object>>> getInstTree() {
        return R.ok(normalizeTreeData(categoryApplicationService.getInstCategoryTree()));
    }

    @GetMapping("/applyTree")
    @Operation(summary = "获取申请分类树", description = "获取申请场景的分类树")
    public R<List<Map<String, Object>>> getApplyTree() {
        return R.ok(normalizeTreeData(categoryApplicationService.getApplyCategoryTree()));
    }

    @GetMapping("/allTree")
    @Operation(summary = "获取所有流程分类树", description = "获取所有流程分类树（含已删除状态）")
    public R<List<Map<String, Object>>> getAllFlowTree(
            @Parameter(description = "是否包含已删除") @RequestParam(required = false, defaultValue = "0") Integer isDeleted) {
        return R.ok(normalizeTreeData(categoryApplicationService.getAllFlowCategoryTree()));
    }

    @GetMapping("/deployTree")
    @Operation(summary = "获取部署流程分类树", description = "获取已部署流程的分类树(含子分类合计的可发起流程数)")
    public R<List<Map<String, Object>>> getDeployTree() {
        // 20260719-分类树数字展示需要按当前用户做权限过滤,这里从 SecurityUtils 取真实登录用户。
        //          前端即使不传任何用户标识,这里也能兜底取到。
        Long userId = null;
        Long deptId = null;
        boolean isAdmin = false;
        try {
            userId = SecurityUtils.getUserId();
            deptId = SecurityUtils.getDeptId();
            isAdmin = SecurityUtils.isAdmin();
        } catch (Exception e) {
            log.warn("读取登录用户信息失败,降级不过滤: {}", e.getMessage());
        }
        return R.ok(normalizeTreeData(categoryApplicationService.getDeployCategoryTree(userId, deptId, isAdmin)));
    }

    @GetMapping("/monitorTree")
    @Operation(summary = "获取监控分类树", description = "获取流程监控场景的分类树")
    public R<List<Map<String, Object>>> getMonitorTree() {
        return R.ok(normalizeTreeData(categoryApplicationService.getMonitorCategoryTree()));
    }

    @GetMapping("/list")
    @Operation(summary = "获取分类列表", description = "获取流程分类列表")
    public R<List<Map<String, Object>>> getCategoryList(
            @Parameter(description = "分类名称") @RequestParam(required = false) String name,
            @Parameter(description = "父分类ID") @RequestParam(required = false) String parentId,
            @Parameter(description = "父分类ID(兼容旧参数)") @RequestParam(required = false) Long pid,
            @Parameter(description = "页码") @RequestParam(required = false, defaultValue = "1") Integer pageNum,
            @Parameter(description = "每页条数") @RequestParam(required = false, defaultValue = "20") Integer pageSize) {
        String resolvedParentId = parentId;
        if ((resolvedParentId == null || resolvedParentId.isBlank()) && pid != null && pid > 0) {
            resolvedParentId = String.valueOf(pid);
        }

        List<Map<String, Object>> raw = categoryApplicationService.getCategoryList(name, resolvedParentId, pageNum, pageSize);
        List<Map<String, Object>> normalized = raw.stream().map(this::normalizeCategoryMap).collect(Collectors.toList());
        return R.ok(normalized);
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取分类详情", description = "根据ID获取分类详情")
    public R<CategoryVO> getCategory(
            @Parameter(description = "分类ID") @PathVariable Long id) {
        return R.ok(categoryApplicationService.getCategoryById(id));
    }

    @PostMapping
    @Operation(summary = "保存流程分类", description = "创建或更新流程分类")
    public R<Void> saveCategory(@RequestBody Map<String, Object> data) {
        // 20261017-R2B(R2-056)：分类增改属管理动作，flow:category:manage 未注册，内联管理员守卫
        assertCategoryManageAdmin();
        Map<String, Object> normalized = new LinkedHashMap<>(data);
        if (normalized.containsKey("name") && !normalized.containsKey("categoryName")) {
            normalized.put("categoryName", normalized.get("name"));
        }
        if (normalized.containsKey("code") && !normalized.containsKey("categoryCode")) {
            normalized.put("categoryCode", normalized.get("code"));
        }
        categoryApplicationService.saveCategory(normalized);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除流程分类", description = "按ID删除流程分类")
    public R<Void> deleteCategory(@PathVariable String id) {
        // 20261017-R2B(R2-056)：删除分类属管理动作，内联管理员守卫
        assertCategoryManageAdmin();
        categoryApplicationService.deleteCategory(id);
        return R.ok();
    }

    private Map<String, Object> normalizeCategoryMap(Map<String, Object> raw) {
        Map<String, Object> row = new LinkedHashMap<>(raw);
        if (!row.containsKey("name") && row.containsKey("categoryName")) {
            row.put("name", row.get("categoryName"));
        }
        if (!row.containsKey("code") && row.containsKey("categoryCode") && row.get("categoryCode") != null) {
            row.put("code", row.get("categoryCode"));
        }
        // parentId 可能是 Long/null，转换为字符串以便前端处理
        if (row.containsKey("parentId") && row.get("parentId") != null) {
            row.put("parentId", String.valueOf(row.get("parentId")));
        }
        return row;
    }

    /**
     * 递归规范化树形数据
     */
    private List<Map<String, Object>> normalizeTreeData(List<Map<String, Object>> tree) {
        if (tree == null || tree.isEmpty()) {
            return tree;
        }
        return tree.stream().map(node -> {
            Map<String, Object> normalized = normalizeCategoryMap(node);
            if (normalized.containsKey("children") && normalized.get("children") != null) {
                Object children = normalized.get("children");
                if (children instanceof List) {
                    normalized.put("children", normalizeTreeData((List<Map<String, Object>>) children));
                }
            }
            return normalized;
        }).collect(Collectors.toList());
    }

    /**
     * 20261017-R2B(R2-056)：流程分类增删改，flow:category:manage 未注册，内联管理员守卫。
     */
    private void assertCategoryManageAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(403, "无权限管理流程分类，请联系管理员");
        }
    }
}

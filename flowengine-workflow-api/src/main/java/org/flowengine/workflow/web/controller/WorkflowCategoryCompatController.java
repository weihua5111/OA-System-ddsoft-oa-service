package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.application.workflow.service.CategoryApplicationService;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 分类管理兼容控制器
 * 对齐新前端 /workflow/procate/* 调用口径
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/procate")
@Tag(name = "流程分类兼容接口", description = "兼容前端 procate 路径")
@SaCheckLogin
public class WorkflowCategoryCompatController {

    private final CategoryApplicationService categoryApplicationService;

    @GetMapping("/tree")
    @Operation(summary = "获取流程分类树(兼容)")
    public R<List<Map<String, Object>>> tree() {
        List<Map<String, Object>> tree = categoryApplicationService.getCategoryTree().stream()
                .map(this::normalizeCategoryMap)
                .collect(Collectors.toList());
        return R.ok(tree);
    }

    @GetMapping("/list")
    @Operation(summary = "获取流程分类列表(兼容)")
    public R<Map<String, Object>> list(
            @Parameter(description = "分类名称") @RequestParam(required = false) String name,
            @Parameter(description = "父级ID") @RequestParam(required = false) String parentId,
            @Parameter(description = "父级ID(兼容旧参数)") @RequestParam(required = false) String pid,
            @Parameter(description = "页码") @RequestParam(required = false) Integer pageNum,
            @Parameter(description = "页码(兼容旧参数)") @RequestParam(required = false) Integer pageNo,
            @Parameter(description = "页码(兼容旧参数)") @RequestParam(required = false) Integer page,
            @Parameter(description = "每页条数") @RequestParam(required = false) Integer pageSize,
            @Parameter(description = "每页条数(兼容旧参数)") @RequestParam(required = false) Integer size) {

        int resolvedPageNum = resolvePositive(pageNum, pageNo, page, 1);
        int resolvedPageSize = resolvePositive(pageSize, size, null, 20);
        if (resolvedPageNum < 1 || resolvedPageSize < 1) {
            return R.fail("分页参数必须大于0");
        }

        String resolvedParentId = firstNonBlank(parentId, pid);
        List<Map<String, Object>> list = categoryApplicationService.getCategoryList(name, resolvedParentId, resolvedPageNum, resolvedPageSize)
                .stream()
                .map(this::normalizeCategoryMap)
                .collect(Collectors.toList());
        long total = categoryApplicationService.countCategoryList(name, resolvedParentId);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("list", list);
        payload.put("data", list);
        payload.put("total", total);
        payload.put("totalCount", total);
        payload.put("pageNum", resolvedPageNum);
        payload.put("pageNo", resolvedPageNum);
        payload.put("page", resolvedPageNum);
        payload.put("pageSize", resolvedPageSize);
        payload.put("size", resolvedPageSize);
        return R.ok(payload);
    }

    @PostMapping
    @Operation(summary = "保存流程分类(兼容)")
    public R<Void> save(@RequestBody Map<String, Object> data) {
        Map<String, Object> normalized = new LinkedHashMap<>(data);
        if (normalized.containsKey("name") && !normalized.containsKey("categoryName")) {
            normalized.put("categoryName", normalized.get("name"));
        }
        if (normalized.containsKey("code") && !normalized.containsKey("categoryCode")) {
            normalized.put("categoryCode", normalized.get("code"));
        }
        if (normalized.containsKey("pid") && !normalized.containsKey("parentId")) {
            normalized.put("parentId", normalized.get("pid"));
        }
        if (normalized.containsKey("sortOrder") && !normalized.containsKey("sort")) {
            normalized.put("sort", normalized.get("sortOrder"));
        }
        if (normalized.containsKey("sort") && !normalized.containsKey("sortOrder")) {
            normalized.put("sortOrder", normalized.get("sort"));
        }
        try {
            categoryApplicationService.saveCategory(normalized);
            return R.ok("success");
        } catch (IllegalArgumentException e) {
            return R.fail("参数错误: " + e.getMessage());
        } catch (IllegalStateException e) {
            return R.fail("状态错误: " + e.getMessage());
        } catch (Exception e) {
            log.error("保存分类失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新流程分类(兼容)")
    public R<Void> update(@PathVariable String id, @RequestBody Map<String, Object> data) {
        Map<String, Object> normalized = new LinkedHashMap<>(data);
        normalized.put("id", id);
        if (normalized.containsKey("name") && !normalized.containsKey("categoryName")) {
            normalized.put("categoryName", normalized.get("name"));
        }
        if (normalized.containsKey("code") && !normalized.containsKey("categoryCode")) {
            normalized.put("categoryCode", normalized.get("code"));
        }
        if (normalized.containsKey("pid") && !normalized.containsKey("parentId")) {
            normalized.put("parentId", normalized.get("pid"));
        }
        if (normalized.containsKey("sortOrder") && !normalized.containsKey("sort")) {
            normalized.put("sort", normalized.get("sortOrder"));
        }
        try {
            categoryApplicationService.updateCategory(normalized);
            return R.ok("success");
        } catch (IllegalArgumentException e) {
            return R.fail("参数错误: " + e.getMessage());
        } catch (IllegalStateException e) {
            return R.fail("状态错误: " + e.getMessage());
        } catch (Exception e) {
            log.error("更新分类失败", e);
            return R.fail("更新失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除流程分类(兼容)")
    public R<Void> delete(@PathVariable String id) {
        log.info("删除流程分类(兼容): id={}", id);
        try {
            categoryApplicationService.deleteCategory(id);
            return R.ok("success");
        } catch (IllegalArgumentException e) {
            return R.fail("参数错误: " + e.getMessage());
        } catch (IllegalStateException e) {
            return R.fail("状态错误: " + e.getMessage());
        } catch (Exception e) {
            log.error("删除分类失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取分类详情(兼容)")
    public R<Map<String, Object>> getById(@PathVariable String id) {
        try {
            Map<String, Object> category = categoryApplicationService.getCategoryById(id);
            return R.ok(normalizeCategoryMap(category));
        } catch (Exception e) {
            log.error("获取分类详情失败", e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    @PostMapping("/sort")
    @Operation(summary = "分类排序(兼容)")
    public R<Void> sort(@RequestBody List<Map<String, Object>> sortList) {
        try {
            categoryApplicationService.sortCategories(sortList);
            return R.ok("success");
        } catch (Exception e) {
            log.error("分类排序失败", e);
            return R.fail("排序失败: " + e.getMessage());
        }
    }

    private Map<String, Object> normalizeCategoryMap(Map<String, Object> raw) {
        Map<String, Object> row = new LinkedHashMap<>(raw);
        if (!row.containsKey("name") && row.containsKey("categoryName")) {
            row.put("name", row.get("categoryName"));
        }
        if (!row.containsKey("code") && row.containsKey("categoryCode")) {
            row.put("code", row.get("categoryCode"));
        }
        if (!row.containsKey("pid") && row.containsKey("parentId")) {
            row.put("pid", row.get("parentId"));
        }
        return row;
    }

    private String firstNonBlank(String preferred, String fallback) {
        if (preferred != null && !preferred.isBlank()) {
            return preferred;
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback;
        }
        return null;
    }

    private int resolvePositive(Integer preferred, Integer fallback, Integer fallback2, int defaultValue) {
        Integer value = preferred != null ? preferred : (fallback != null ? fallback : fallback2);
        if (value == null) {
            return defaultValue;
        }
        return value;
    }
}

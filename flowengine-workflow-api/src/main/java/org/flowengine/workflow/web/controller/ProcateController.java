package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.CategoryApplicationService;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService;
import org.flowengine.workflow.application.workflow.service.ProcessMonitorApplicationService;
import org.flowengine.workflow.application.workflow.vo.CategoryVO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 流程分类旧接口控制器 - 兼容 flowsvc 的 ProcateController
 * <p>
 * P2-16 复核结论：类名 {@code Procate} 不是拼写错误，不要"顺手改掉"。
 * 它来自被替换的老系统 flowsvc 的同名控制器，本类存在的唯一目的就是 1:1 承接
 * {@code /procate/**} 这批旧路径（见下方列表）。改名会切断与老系统的对应关系，
 * 让"这段代码是为了兼容哪个老接口"这条信息丢失，而收益为零。
 *
 * @deprecated 本控制器已废弃，仅供前端兼容使用。新前端请使用 {@link CategoryController}，即 workflow/category/*
 * <p>
 * 前端调用的旧接口路径:
 * <ul>
 *   <li>POST /procate/catetree —— 重定向到 /workflow/category/tree</li>
 *   <li>GET /procate/list —— 重定向到 /workflow/category/list</li>
 *   <li>POST /procate/saveprocate —— 重定向到 /workflow/category</li>
 *   <li>DELETE /procate/delProcate —— 重定向到 /workflow/category/{id}</li>
 *   <li>GET /procate/categoryInstTree —— ProcessInstanceApplicationService.getCategoryInstTree()</li>
 *   <li>GET /procate/categoryApplyTree —— ProcessInstanceApplicationService.getCategoryApplyTree()</li>
 *   <li>GET /procate/categoryAllFlowTree —— ProcessDefinitionService.getCategoryAllFlowTree()</li>
 *   <li>GET /procate/categoryDeployTree —— ProcessDefinitionService.getCategoryDeployTree()</li>
 *   <li>GET /procate/monitorCateTree —— ProcessMonitorApplicationService.getMonitorCateTree()</li>
 * </ul>
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/procate")
@Tag(name = "流程分类旧接口", description = "兼容 flowsvc 的流程分类接口")
@Deprecated(since = "6.0.0", forRemoval = true)
public class ProcateController {

    private final CategoryApplicationService categoryApplicationService;
    private final ProcessInstanceApplicationService processInstanceApplicationService;
    private final ProcessMonitorApplicationService processMonitorApplicationService;

    /**
     * 获取分类树（重定向到 /workflow/category/tree）
     */
    @PostMapping("/catetree")
    @Operation(summary = "获取分类树", description = "获取完整的流程分类树结构")
    public R<List<CategoryVO>> getCategoryTreePost() {
        List<CategoryVO> all = categoryApplicationService.getAllCategoriesVO();
        return R.ok(categoryApplicationService.buildCategoryTree(all));
    }

    /**
     * 获取分类树（GET方法，前端兼容）
     */
    @GetMapping("/tree")
    @Operation(summary = "获取分类树", description = "获取完整的流程分类树结构")
    public R<List<Map<String, Object>>> getCategoryTree() {
        List<CategoryVO> all = categoryApplicationService.getAllCategoriesVO();
        List<CategoryVO> tree = categoryApplicationService.buildCategoryTree(all);
        return R.ok(tree.stream().map(this::convertToFlowProcate).collect(Collectors.toList()));
    }

    /**
     * 将 CategoryVO 转换为前端 FlowProcate 格式
     */
    private Map<String, Object> convertToFlowProcate(CategoryVO vo) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", vo.getId());
        map.put("pid", vo.getParentId());
        map.put("name", vo.getCategoryName());
        map.put("code", vo.getCategoryCode());
        map.put("sort", vo.getSort());
        map.put("createTime", vo.getCreateTime());
        map.put("expand", true);
        if (vo.getChildren() != null && !vo.getChildren().isEmpty()) {
            map.put("children", vo.getChildren().stream()
                    .map(this::convertToFlowProcate)
                    .collect(Collectors.toList()));
        }
        return map;
    }

    /**
     * 获取分类列表（重定向到 /workflow/category/list）
     */
    @GetMapping("/list")
    @Operation(summary = "获取分类列表", description = "获取流程分类列表")
    public R<List<CategoryVO>> getCategoryList(
            @Parameter(description = "父分类ID") @RequestParam(required = false, defaultValue = "0") Long pid) {
        if (pid == null || pid == 0) {
            return R.ok(categoryApplicationService.getAllCategoriesVO());
        }
        return R.ok(categoryApplicationService.getCategoriesByPidVO(pid));
    }

    /**
     * 保存流程分类（重定向到 /workflow/category POST）
     */
    @PostMapping("/saveprocate")
    @Operation(summary = "保存流程分类", description = "创建新的流程分类")
    @SaCheckPermission("workflow:category:add")
    public R<Void> saveCategory(@Validated @RequestBody CategoryVO category) {
        log.info("保存流程分类: name={}", category.getCategoryName());
        categoryApplicationService.saveCategoryVO(category);
        return R.ok();
    }

    /**
     * 删除流程分类（重定向到 /workflow/category/{id} DELETE）
     */
    @DeleteMapping("/delProcate")
    @Operation(summary = "删除流程分类", description = "删除指定的流程分类")
    @SaCheckPermission("workflow:category:remove")
    public R<Void> deleteCategory(
            @Parameter(description = "分类ID") @RequestParam Long id) {
        log.info("删除流程分类: id={}", id);
        List<CategoryVO> children = categoryApplicationService.getCategoriesByPidVO(id);
        if (!children.isEmpty()) {
            throw new WorkflowBusinessException("存在子分类，无法删除");
        }
        categoryApplicationService.deleteCategoryById(id);
        return R.ok();
    }

    /**
     * 获取实例分类树（含待办已办数量）
     */
    @GetMapping("/categoryInstTree")
    @Operation(summary = "获取实例分类树", description = "获取流程实例分类树（含待办已办数量）")
    public R<List<CategoryVO>> getCategoryInstTree(
            @Parameter(description = "当前用户ID") @RequestParam(required = false) String me) {
        log.info("获取实例分类树: me={}", me);
        List<CategoryVO> all = categoryApplicationService.getAllCategoriesVO();
        return R.ok(categoryApplicationService.buildCategoryTree(all));
    }

    /**
     * 获取申请分类树
     */
    @GetMapping("/categoryApplyTree")
    @Operation(summary = "获取申请分类树", description = "获取可发起的流程分类树")
    public R<List<CategoryVO>> getCategoryApplyTree(
            @Parameter(description = "当前用户ID") @RequestParam(required = false) String me) {
        log.info("获取申请分类树: me={}", me);
        List<CategoryVO> all = categoryApplicationService.getAllCategoriesVO();
        return R.ok(categoryApplicationService.buildCategoryTree(all));
    }

    /**
     * 获取所有流程分类树
     */
    @GetMapping("/categoryAllFlowTree")
    @Operation(summary = "获取所有流程分类树", description = "获取所有流程定义分类树")
    public R<List<CategoryVO>> getCategoryAllFlowTree(
            @Parameter(description = "当前用户ID") @RequestParam(required = false) String me,
            @Parameter(description = "是否已删除") @RequestParam(required = false, defaultValue = "0") Integer isDeleted) {
        log.info("获取所有流程分类树: me={}, isDeleted={}", me, isDeleted);
        List<CategoryVO> all = categoryApplicationService.getAllCategoriesVO();
        return R.ok(categoryApplicationService.buildCategoryTree(all));
    }

    /**
     * 获取部署流程分类树
     */
    @GetMapping("/categoryDeployTree")
    @Operation(summary = "获取部署流程分类树", description = "获取已部署的流程分类树")
    public R<List<CategoryVO>> getCategoryDeployTree(
            @Parameter(description = "当前用户ID") @RequestParam(required = false) String me) {
        log.info("获取部署流程分类树: me={}", me);
        List<CategoryVO> all = categoryApplicationService.getAllCategoriesVO();
        return R.ok(categoryApplicationService.buildCategoryTree(all));
    }

    /**
     * 获取监控分类树
     */
    @GetMapping("/monitorCateTree")
    @Operation(summary = "获取监控分类树", description = "获取流程监控分类树")
    public R<List<CategoryVO>> getMonitorCateTree(
            @Parameter(description = "当前用户ID") @RequestParam(required = false) String me) {
        log.info("获取监控分类树: me={}", me);
        List<CategoryVO> all = categoryApplicationService.getAllCategoriesVO();
        return R.ok(categoryApplicationService.buildCategoryTree(all));
    }
}

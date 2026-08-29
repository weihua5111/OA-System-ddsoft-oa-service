package org.flowengine.admin.web.cqrs;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.domain.cqrs.query.dept.DeptQuery;
import org.flowengine.domain.cqrs.query.dept.DeptQueryResult;
import org.flowengine.application.cqrs.query.DeptQueryHandler;
import org.springframework.web.bind.annotation.*;

/**
 * 部门查询控制器（CQRS 读端）
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务108
 */
@Slf4j
@RestController("feDeptQueryController")
@RequiredArgsConstructor
@Tag(name = "系统管理-部门(CQRS-Query)", description = "部门查询接口")
@RequestMapping("/fe/cqrs/dept")
public class DeptQueryController {

    private final DeptQueryHandler deptQueryHandler;

    /**
     * 查询部门详情
     */
    @SaCheckPermission("system:dept:query")
    @GetMapping("/{deptId}")
    @Operation(summary = "查询部门详情")
    public R<DeptQueryResult> getById(@PathVariable Long deptId) {
        return R.ok(deptQueryHandler.handle(DeptQuery.ofId(deptId)));
    }

    /**
     * 查询部门树（完整树）
     */
    @SaCheckPermission("system:dept:list")
    @GetMapping("/tree")
    @Operation(summary = "查询部门树", description = "返回完整的部门树结构，用于前端树形组件")
    public R<DeptQueryResult> getTree() {
        String tenantIdStr = LoginHelper.getTenantId();
        Long tenantId = tenantIdStr != null ? Long.parseLong(tenantIdStr) : null;
        return R.ok(deptQueryHandler.handle(DeptQuery.tree(tenantId)));
    }

    /**
     * 查询父部门下的直接子部门
     */
    @SaCheckPermission("system:dept:list")
    @GetMapping("/children/{parentId}")
    @Operation(summary = "查询子部门")
    public R<DeptQueryResult> getChildren(
            @Parameter(description = "父部门ID（0=根）") @PathVariable Long parentId) {
        DeptQuery query = new DeptQuery();
        String tenantIdStr = LoginHelper.getTenantId();
        Long tenantId = tenantIdStr != null ? Long.parseLong(tenantIdStr) : null;
        query.setTenantId(tenantId);
        query.setParentId(parentId);
        query.setPageSize(1000);
        return R.ok(deptQueryHandler.handle(query));
    }

    /**
     * 查询叶子节点部门
     */
    @SaCheckPermission("system:dept:list")
    @GetMapping("/leaf")
    @Operation(summary = "查询叶子部门")
    public R<DeptQueryResult> getLeafDepts() {
        DeptQuery query = new DeptQuery();
        String tenantIdStr = LoginHelper.getTenantId();
        Long tenantId = tenantIdStr != null ? Long.parseLong(tenantIdStr) : null;
        query.setTenantId(tenantId);
        query.setLeafOnly(true);
        return R.ok(deptQueryHandler.handle(query));
    }

    /**
     * 分页查询部门
     */
    @SaCheckPermission("system:dept:list")
    @GetMapping("/page")
    @Operation(summary = "分页查询部门")
    public R<DeptQueryResult> getPage(
            @Parameter(description = "部门名称") @RequestParam(required = false) String deptName,
            @Parameter(description = "状态") @RequestParam(required = false) String status,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize) {
        DeptQuery query = new DeptQuery();
        String tenantIdStr = LoginHelper.getTenantId();
        Long tenantId = tenantIdStr != null ? Long.parseLong(tenantIdStr) : null;
        query.setTenantId(tenantId);
        query.setDeptName(deptName);
        query.setStatus(status);
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        return R.ok(deptQueryHandler.handle(query));
    }
}

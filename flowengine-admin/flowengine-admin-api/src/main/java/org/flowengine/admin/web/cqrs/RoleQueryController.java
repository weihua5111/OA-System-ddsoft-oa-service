package org.flowengine.admin.web.cqrs;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.domain.cqrs.query.role.RoleQuery;
import org.flowengine.domain.cqrs.query.role.RoleQueryResult;
import org.flowengine.application.cqrs.query.RoleQueryHandler;
import org.springframework.web.bind.annotation.*;

/**
 * 角色查询控制器（CQRS 读端）
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务108
 */
@Slf4j
@RestController("feRoleQueryController")
@RequiredArgsConstructor
@Tag(name = "系统管理-角色(CQRS-Query)", description = "角色查询接口")
@RequestMapping("/fe/cqrs/role")
public class RoleQueryController {

    private final RoleQueryHandler roleQueryHandler;

    /**
     * 根据ID查询角色
     */
    @SaCheckPermission("system:role:query")
    @GetMapping("/{roleId}")
    @Operation(summary = "查询角色详情")
    public R<RoleQueryResult> getById(@PathVariable Long roleId) {
        return R.ok(roleQueryHandler.handle(RoleQuery.ofId(roleId)));
    }

    /**
     * 根据角色key查询
     */
    @SaCheckPermission("system:role:query")
    @GetMapping("/key/{roleKey}")
    @Operation(summary = "根据角色key查询")
    public R<RoleQueryResult> getByRoleKey(@PathVariable String roleKey) {
        return R.ok(roleQueryHandler.handle(RoleQuery.ofRoleKey(roleKey)));
    }

    /**
     * 查询租户下所有正常角色
     */
    @SaCheckPermission("system:role:list")
    @GetMapping("/list")
    @Operation(summary = "查询角色列表")
    public R<RoleQueryResult> getList(
            @Parameter(description = "关键词") @RequestParam(required = false) String keyword,
            @Parameter(description = "状态") @RequestParam(required = false) String status) {
        RoleQuery query = RoleQuery.ofTenant(Long.valueOf(LoginHelper.getTenantId()));
        query.setKeyword(keyword);
        query.setStatus(status);
        query.setPageSize(1000);
        return R.ok(roleQueryHandler.handle(query));
    }

    /**
     * 查询所有正常状态角色（用于权限分配）
     */
    @SaCheckPermission("system:role:list")
    @GetMapping("/normal/list")
    @Operation(summary = "查询所有正常角色")
    public R<RoleQueryResult> getNormalList() {
        return R.ok(roleQueryHandler.handle(RoleQuery.normalOnly(Long.valueOf(LoginHelper.getTenantId()))));
    }
}

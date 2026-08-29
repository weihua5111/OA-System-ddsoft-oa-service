package org.flowengine.admin.web.cqrs;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.domain.cqrs.query.user.UserQuery;
import org.flowengine.domain.cqrs.query.user.UserQueryResult;
import org.flowengine.application.cqrs.query.UserQueryHandler;
import org.springframework.web.bind.annotation.*;

/**
 * 用户查询控制器（CQRS 读端）
 * <p>
 * 职责：仅处理用户读操作，所有请求走 ReadModel 查询路径。
 * <p>
 * 设计原则：
 * - Controller 只做参数接收、权限校验、返回结果（≤30行）
 * - 业务逻辑下沉到 QueryHandler
 * - 返回 ReadModel，不返回领域实体
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务108
 */
@Slf4j
@RestController("feUserQueryController")
@RequiredArgsConstructor
@Tag(name = "系统管理-用户(CQRS-Query)", description = "用户查询接口（仅读操作）")
@RequestMapping("/fe/cqrs/user")
public class UserQueryController {

    private final UserQueryHandler userQueryHandler;

    // ==================== 单条查询 ====================

    /**
     * 根据ID查询用户（ReadModel）
     */
    @SaCheckPermission("system:user:query")
    @GetMapping("/{userId}")
    @Operation(summary = "查询用户详情", description = "根据用户ID查询用户详情，走读模型路径")
    public R<UserQueryResult> getById(
            @Parameter(description = "用户ID") @PathVariable Long userId) {
        UserQuery query = UserQuery.ofId(userId);
        return R.ok(userQueryHandler.handle(query));
    }

    /**
     * 根据用户名查询用户
     */
    @SaCheckPermission("system:user:query")
    @GetMapping("/username/{userName}")
    @Operation(summary = "根据用户名查询")
    public R<UserQueryResult> getByUserName(
            @Parameter(description = "用户名") @PathVariable String userName) {
        return R.ok(userQueryHandler.handle(UserQuery.ofUserName(userName)));
    }

    /**
     * 根据手机号查询用户
     */
    @SaCheckPermission("system:user:query")
    @GetMapping("/phone/{phone}")
    @Operation(summary = "根据手机号查询")
    public R<UserQueryResult> getByPhone(
            @Parameter(description = "手机号") @PathVariable String phone) {
        return R.ok(userQueryHandler.handle(UserQuery.ofPhone(phone)));
    }

    // ==================== 批量查询 ====================

    /**
     * 批量查询用户（IN 查询）
     */
    @SaCheckPermission("system:user:query")
    @PostMapping("/batch")
    @Operation(summary = "批量查询用户", description = "根据用户ID列表批量查询用户")
    public R<UserQueryResult> getByIds(@RequestBody java.util.List<Long> userIds) {
        UserQuery query = new UserQuery();
        query.setUserIds(userIds);
        return R.ok(userQueryHandler.handle(query));
    }

    // ==================== 分页查询 ====================

    /**
     * 分页查询用户列表（ReadModel路径）
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/page")
    @Operation(summary = "分页查询用户列表", description = "支持多条件筛选，返回ReadModel")
    public R<UserQueryResult> getPage(
            @Parameter(description = "部门ID") @RequestParam(required = false) Long deptId,
            @Parameter(description = "角色ID") @RequestParam(required = false) Long roleId,
            @Parameter(description = "状态") @RequestParam(required = false) String status,
            @Parameter(description = "关键词") @RequestParam(required = false) String keyword,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "排序字段") @RequestParam(defaultValue = "createTime") String orderBy,
            @Parameter(description = "排序方向") @RequestParam(defaultValue = "desc") String sortDirection) {
        UserQuery query = new UserQuery();
        query.setDeptId(deptId);
        query.setRoleId(roleId);
        query.setStatus(status);
        query.setKeyword(keyword);
        String tenantIdStr = LoginHelper.getTenantId();
        Long tenantId = tenantIdStr != null ? Long.parseLong(tenantIdStr) : null;
        query.setTenantId(tenantId);
        query.setPageNum(pageNum);
        query.setPageSize(Math.min(pageSize, 100));
        query.setOrderBy(orderBy);
        query.setSortDirection(sortDirection);
        return R.ok(userQueryHandler.handle(query));
    }

    // ==================== 统计查询 ====================

    /**
     * 查询部门下所有用户
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/dept/{deptId}")
    @Operation(summary = "查询部门下用户")
    public R<UserQueryResult> getByDeptId(
            @Parameter(description = "部门ID") @PathVariable Long deptId,
            @Parameter(description = "是否包含子部门用户") @RequestParam(defaultValue = "true") boolean includeChildren) {
        UserQuery query = UserQuery.ofDeptId(deptId);
        return R.ok(userQueryHandler.handle(query));
    }

    /**
     * 查询角色下的所有用户
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/role/{roleId}")
    @Operation(summary = "查询角色下用户")
    public R<UserQueryResult> getByRoleId(
            @Parameter(description = "角色ID") @PathVariable Long roleId) {
        UserQuery query = new UserQuery();
        query.setRoleId(roleId);
        return R.ok(userQueryHandler.handle(query));
    }
}

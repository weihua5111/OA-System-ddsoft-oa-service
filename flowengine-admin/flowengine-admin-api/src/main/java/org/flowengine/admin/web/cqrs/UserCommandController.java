package org.flowengine.admin.web.cqrs;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.domain.cqrs.command.user.CreateUserCommand;
import org.flowengine.domain.cqrs.command.user.UpdateUserCommand;
import org.flowengine.domain.cqrs.command.user.DeleteUserCommand;
import org.flowengine.application.cqrs.command.UserCommandHandler;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 用户命令控制器（CQRS 写端）
 * <p>
 * 职责：仅处理用户写操作（创建/更新/删除），走命令处理路径。
 * 命令执行后发布领域事件，异步同步到 ReadModel。
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务108
 */
@Slf4j
@Validated
@RestController("feUserCommandController")
@RequiredArgsConstructor
@Tag(name = "系统管理-用户(CQRS-Command)", description = "用户命令接口（仅写操作）")
@RequestMapping("/fe/cqrs/user")
public class UserCommandController {

    private final UserCommandHandler userCommandHandler;

    /**
     * 创建用户
     */
    @SaCheckPermission("system:user:add")
    @PostMapping
    @Operation(summary = "创建用户", description = "创建新用户，发布领域事件异步同步到ReadModel")
    public R<Void> create(@Valid @RequestBody CreateUserRequest request) {
        CreateUserCommand cmd = CreateUserCommand.of(
                request.userName(),
                request.nickName(),
                request.password(),
                request.deptId(),
                Long.valueOf(LoginHelper.getTenantId()),
                LoginHelper.getUsername()
        );
        cmd.setEmail(request.email());
        cmd.setPhonenumber(request.phonenumber());
        cmd.setSex(request.sex());
        cmd.setRoleIds(request.roleIds());
        cmd.setRemark(request.remark());

        CommandResult result = userCommandHandler.handle(cmd);
        if (result.isSuccess()) {
            return R.ok();
        }
        return R.fail(result.getMessage());
    }

    /**
     * 更新用户
     */
    @SaCheckPermission("system:user:edit")
    @PutMapping("/{userId}")
    @Operation(summary = "更新用户", description = "更新用户信息，发布领域事件异步同步到ReadModel")
    public R<Void> update(
            @Parameter(description = "用户ID") @PathVariable Long userId,
            @Valid @RequestBody UpdateUserRequest request) {
        UpdateUserCommand cmd = new UpdateUserCommand();
        cmd.setUserId(userId);
        cmd.setNickName(request.nickName());
        cmd.setEmail(request.email());
        cmd.setPhonenumber(request.phonenumber());
        cmd.setSex(request.sex());
        cmd.setDeptId(request.deptId());
        cmd.setRoleIds(request.roleIds());
        cmd.setStatus(request.status());
        cmd.setOperatorUserId(Long.valueOf(LoginHelper.getUsername()));
        cmd.setRemark(request.remark());

        CommandResult result = userCommandHandler.handle(cmd);
        if (result.isSuccess()) {
            return R.ok();
        }
        return R.fail(result.getMessage());
    }

    /**
     * 删除用户
     */
    @SaCheckPermission("system:user:remove")
    @DeleteMapping("/{userId}")
    @Operation(summary = "删除用户", description = "软删除用户，发布领域事件")
    public R<Void> delete(
            @Parameter(description = "用户ID") @PathVariable Long userId) {
        DeleteUserCommand cmd = DeleteUserCommand.of(userId, LoginHelper.getUsername());
        CommandResult result = userCommandHandler.handle(cmd);
        if (result.isSuccess()) {
            return R.ok();
        }
        return R.fail(result.getMessage());
    }

    // ==================== DTO ====================

    public record CreateUserRequest(
            @Parameter(description = "用户名") String userName,
            @Parameter(description = "昵称") String nickName,
            @Parameter(description = "密码") String password,
            @Parameter(description = "部门ID") Long deptId,
            @Parameter(description = "邮箱") String email,
            @Parameter(description = "手机号") String phonenumber,
            @Parameter(description = "性别") String sex,
            @Parameter(description = "角色ID列表") java.util.List<Long> roleIds,
            @Parameter(description = "备注") String remark
    ) {}

    public record UpdateUserRequest(
            @Parameter(description = "昵称") String nickName,
            @Parameter(description = "邮箱") String email,
            @Parameter(description = "手机号") String phonenumber,
            @Parameter(description = "性别") String sex,
            @Parameter(description = "部门ID") Long deptId,
            @Parameter(description = "角色ID列表") java.util.List<Long> roleIds,
            @Parameter(description = "状态") String status,
            @Parameter(description = "备注") String remark
    ) {}
}

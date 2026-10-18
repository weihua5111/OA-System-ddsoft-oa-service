package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.dto.SysUserDetailDTO;
import org.flowengine.admin.application.dto.SysUserPageDTO;
import org.flowengine.admin.application.dto.SysUserSaveDTO;
import org.flowengine.admin.application.service.SysUserApplicationService;
import org.flowengine.admin.domain.entity.SysUserEntity;
import org.flowengine.common.result.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 系统用户管理REST API
 * 参照oa-jees… jeespring UserController实现
 */
@Slf4j
@RestController("feSysUserController")
@RequiredArgsConstructor
@RequestMapping("/fe/admin/sys/user")
@Tag(name = "系统用户管理", description = "用户管理相关接口")
public class SysUserController {

    private final SysUserApplicationService userService;

    @GetMapping("/page")
    @Operation(summary = "分页查询用户列表")
    @SaCheckPermission("system:user:query")
    public R<IPage<SysUserEntity>> page(@Validated SysUserPageDTO dto) {
        IPage<SysUserEntity> page = userService.findPage(dto);
        return R.ok(page);
    }

    @GetMapping("/list")
    @Operation(summary = "查询用户列表")
    @SaCheckPermission("system:user:query")
    public R<List<SysUserEntity>> list(SysUserPageDTO dto) {
        dto.setPageNum(1);
        dto.setPageSize(1000);
        IPage<SysUserEntity> page = userService.findPage(dto);
        return R.ok(page.getRecords());
    }

    @GetMapping("/{userId}")
    @Operation(summary = "获取用户详情")
    @SaCheckPermission("system:user:query")
    public R<SysUserDetailDTO> getDetail(
            @Parameter(description = "用户ID") @PathVariable Long userId) {
        SysUserDetailDTO detail = userService.getDetail(userId);
        return R.ok(detail);
    }

    // 20261018-chenweihua-安全整改：原先硬编码 getDetail(1L)，任何登录用户访问
    // /info 都会拿到 1 号（超级管理员）的完整资料 DTO，且返回体与真实身份不一致会
    // 导致前端个人信息区展示错乱。改为取真实登录用户；本端点返回的是「我自己」，
    // 不需要功能级权限码，全局登录校验即足够。
    @GetMapping("/info")
    @Operation(summary = "获取当前登录用户信息")
    public R<SysUserDetailDTO> getCurrentUser() {
        return R.ok(userService.getDetail(LoginHelper.getUserId()));
    }

    @GetMapping("/dept/{deptId}")
    @Operation(summary = "查询部门下所有用户")
    @SaCheckPermission("system:user:query")
    public R<List<SysUserEntity>> findByDeptId(
            @Parameter(description = "部门ID") @PathVariable Long deptId) {
        List<SysUserEntity> users = userService.findByDeptId(deptId);
        return R.ok(users);
    }

    @GetMapping("/role/{roleId}")
    @Operation(summary = "查询角色下所有用户")
    @SaCheckPermission("system:user:query")
    public R<List<SysUserEntity>> findByRoleId(
            @Parameter(description = "角色ID") @PathVariable Long roleId) {
        List<SysUserEntity> users = userService.findByRoleId(roleId);
        return R.ok(users);
    }

    @PostMapping
    @Operation(summary = "创建用户")
    @SaCheckPermission("system:user:add")
    public R<SysUserEntity> create(@Validated @RequestBody SysUserSaveDTO dto) {
        SysUserEntity user = userService.create(dto);
        return R.ok(user);
    }

    @PutMapping("/{userId}")
    @Operation(summary = "更新用户")
    @SaCheckPermission("system:user:edit")
    public R<SysUserEntity> update(
            @Parameter(description = "用户ID") @PathVariable Long userId,
            @Validated @RequestBody SysUserSaveDTO dto) {
        SysUserEntity user = userService.update(userId, dto);
        return R.ok(user);
    }

    @DeleteMapping("/{userId}")
    @Operation(summary = "删除用户")
    @SaCheckPermission("system:user:remove")
    public R<Void> delete(
            @Parameter(description = "用户ID") @PathVariable Long userId) {
        userService.delete(userId);
        return R.ok();
    }

    @DeleteMapping("/batch")
    @Operation(summary = "批量删除用户")
    @SaCheckPermission("system:user:remove")
    public R<Integer> deleteBatch(
            @Parameter(description = "用户ID，多个用逗号分隔") @RequestParam String ids) {
        int count = userService.deleteBatch(ids);
        return R.ok(count);
    }

    @PutMapping("/{userId}/status")
    @Operation(summary = "修改用户状态")
    @SaCheckPermission("system:user:edit")
    public R<Void> changeStatus(
            @Parameter(description = "用户ID") @PathVariable Long userId,
            @Parameter(description = "状态（0=正常，1=停用）") @RequestParam String status) {
        userService.changeStatus(userId, status);
        return R.ok();
    }

    @PutMapping("/{userId}/reset-password")
    @Operation(summary = "重置用户密码")
    @SaCheckPermission("system:user:edit")
    public R<Void> resetPassword(
            @Parameter(description = "用户ID") @PathVariable Long userId,
            @Parameter(description = "新密码") @RequestParam(required = false) String newPassword) {
        userService.resetPassword(userId, newPassword != null ? newPassword : "123456");
        return R.ok();
    }

    // 20261018-chenweihua-安全整改：原先目标用户硬编码 1L 且无鉴权注解，
    // 任意登录用户可对本端点反复试探 1 号（超管）旧密码；服务层虽校验旧密码，
    // 但该端点无失败计数与锁定，爆破不触发任何限流，审计日志归属也记错人。
    @PutMapping("/password")
    @Operation(summary = "修改密码")
    @SaCheckLogin
    public R<Void> changePassword(
            @Parameter(description = "旧密码") @RequestParam String oldPassword,
            @Parameter(description = "新密码") @RequestParam String newPassword) {
        userService.changePassword(LoginHelper.getUserId(), oldPassword, newPassword);
        return R.ok();
    }

    // 20261018-chenweihua-安全整改：账号/手机号存在性枚举会喂给撞库，
    // 按 sys_user 读权限口径收敛，不再对任意登录用户开放。
    @GetMapping("/check/userName")
    @Operation(summary = "检查登录账号是否唯一")
    @SaCheckPermission("system:user:query")
    public R<Boolean> checkUserNameUnique(
            @Parameter(description = "登录账号") @RequestParam String userName) {
        SysUserEntity user = userService.getByUserName(userName);
        return R.ok(user == null);
    }

    @GetMapping("/check/phonenumber")
    @Operation(summary = "检查手机号码是否唯一")
    @SaCheckPermission("system:user:query")
    public R<Boolean> checkPhonenumberUnique(
            @Parameter(description = "手机号码") @RequestParam String phonenumber) {
        SysUserEntity user = userService.getByPhonenumber(phonenumber);
        return R.ok(user == null);
    }
}

package org.flowengine.admin.web.admin;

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
    public R<IPage<SysUserEntity>> page(@Validated SysUserPageDTO dto) {
        IPage<SysUserEntity> page = userService.findPage(dto);
        return R.ok(page);
    }

    @GetMapping("/list")
    @Operation(summary = "查询用户列表")
    public R<List<SysUserEntity>> list(SysUserPageDTO dto) {
        dto.setPageNum(1);
        dto.setPageSize(1000);
        IPage<SysUserEntity> page = userService.findPage(dto);
        return R.ok(page.getRecords());
    }

    @GetMapping("/{userId}")
    @Operation(summary = "获取用户详情")
    public R<SysUserDetailDTO> getDetail(
            @Parameter(description = "用户ID") @PathVariable Long userId) {
        SysUserDetailDTO detail = userService.getDetail(userId);
        return R.ok(detail);
    }

    @GetMapping("/info")
    @Operation(summary = "获取当前登录用户信息")
    public R<SysUserDetailDTO> getCurrentUser() {
        // TODO: 从Token获取当前用户ID
        SysUserDetailDTO detail = userService.getDetail(1L);
        return R.ok(detail);
    }

    @GetMapping("/dept/{deptId}")
    @Operation(summary = "查询部门下所有用户")
    public R<List<SysUserEntity>> findByDeptId(
            @Parameter(description = "部门ID") @PathVariable Long deptId) {
        List<SysUserEntity> users = userService.findByDeptId(deptId);
        return R.ok(users);
    }

    @GetMapping("/role/{roleId}")
    @Operation(summary = "查询角色下所有用户")
    public R<List<SysUserEntity>> findByRoleId(
            @Parameter(description = "角色ID") @PathVariable Long roleId) {
        List<SysUserEntity> users = userService.findByRoleId(roleId);
        return R.ok(users);
    }

    @PostMapping
    @Operation(summary = "创建用户")
    public R<SysUserEntity> create(@Validated @RequestBody SysUserSaveDTO dto) {
        SysUserEntity user = userService.create(dto);
        return R.ok(user);
    }

    @PutMapping("/{userId}")
    @Operation(summary = "更新用户")
    public R<SysUserEntity> update(
            @Parameter(description = "用户ID") @PathVariable Long userId,
            @Validated @RequestBody SysUserSaveDTO dto) {
        SysUserEntity user = userService.update(userId, dto);
        return R.ok(user);
    }

    @DeleteMapping("/{userId}")
    @Operation(summary = "删除用户")
    public R<Void> delete(
            @Parameter(description = "用户ID") @PathVariable Long userId) {
        userService.delete(userId);
        return R.ok();
    }

    @DeleteMapping("/batch")
    @Operation(summary = "批量删除用户")
    public R<Integer> deleteBatch(
            @Parameter(description = "用户ID，多个用逗号分隔") @RequestParam String ids) {
        int count = userService.deleteBatch(ids);
        return R.ok(count);
    }

    @PutMapping("/{userId}/status")
    @Operation(summary = "修改用户状态")
    public R<Void> changeStatus(
            @Parameter(description = "用户ID") @PathVariable Long userId,
            @Parameter(description = "状态（0=正常，1=停用）") @RequestParam String status) {
        userService.changeStatus(userId, status);
        return R.ok();
    }

    @PutMapping("/{userId}/reset-password")
    @Operation(summary = "重置用户密码")
    public R<Void> resetPassword(
            @Parameter(description = "用户ID") @PathVariable Long userId,
            @Parameter(description = "新密码") @RequestParam(required = false) String newPassword) {
        userService.resetPassword(userId, newPassword != null ? newPassword : "123456");
        return R.ok();
    }

    @PutMapping("/password")
    @Operation(summary = "修改密码")
    public R<Void> changePassword(
            @Parameter(description = "旧密码") @RequestParam String oldPassword,
            @Parameter(description = "新密码") @RequestParam String newPassword) {
        // TODO: 从Token获取当前用户ID
        userService.changePassword(1L, oldPassword, newPassword);
        return R.ok();
    }

    @GetMapping("/check/userName")
    @Operation(summary = "检查登录账号是否唯一")
    public R<Boolean> checkUserNameUnique(
            @Parameter(description = "登录账号") @RequestParam String userName) {
        SysUserEntity user = userService.getByUserName(userName);
        return R.ok(user == null);
    }

    @GetMapping("/check/phonenumber")
    @Operation(summary = "检查手机号码是否唯一")
    public R<Boolean> checkPhonenumberUnique(
            @Parameter(description = "手机号码") @RequestParam String phonenumber) {
        SysUserEntity user = userService.getByPhonenumber(phonenumber);
        return R.ok(user == null);
    }
}

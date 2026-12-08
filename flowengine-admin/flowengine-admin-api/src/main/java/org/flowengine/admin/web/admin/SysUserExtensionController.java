package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.service.SysUserExtensionService;
import org.flowengine.admin.domain.entity.SysUserContact;
import org.flowengine.admin.domain.entity.SysUserDegree;
import org.flowengine.admin.domain.entity.SysUserExtension;
import org.flowengine.admin.domain.entity.SysUserJob;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 用户扩展信息控制器
 * 高性能设计要点：
 * 1. 分层明确，无业务逻辑
 * 2. 统一响应格式 R<T>
 * 3. 支持批量操作
 */
@Slf4j
@Validated
@RestController("feSysUserExtensionController")
@RequestMapping("/fe/system/user/extension")
@RequiredArgsConstructor
public class SysUserExtensionController {

    private final SysUserExtensionService extensionService;

    // ==================== 工作经历 ====================

    /**
     * 获取用户工作经历列表
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/job/list/{userId}")
    public R<List<SysUserJob>> getUserJobs(@PathVariable Long userId) {
        return R.ok(extensionService.getUserJobs(userId));
    }

    /**
     * 获取工作经历详情
     */
    @SaCheckPermission("system:user:query")
    @GetMapping("/job/{jobId}")
    public R<SysUserJob> getUserJob(@PathVariable Long jobId) {
        return R.ok(extensionService.getUserJob(jobId));
    }

    /**
     * 新增工作经历
     */
    @SaCheckPermission("system:user:add")
    @PostMapping("/job")
    public R<Void> addUserJob(@Validated @RequestBody SysUserJob job) {
        return toAjax(extensionService.addUserJob(job));
    }

    /**
     * 更新工作经历
     */
    @SaCheckPermission("system:user:edit")
    @PutMapping("/job")
    public R<Void> updateUserJob(@Validated @RequestBody SysUserJob job) {
        return toAjax(extensionService.updateUserJob(job));
    }

    /**
     * 删除工作经历
     */
    @SaCheckPermission("system:user:remove")
    @DeleteMapping("/job/{jobId}")
    public R<Void> deleteUserJob(@PathVariable Long jobId) {
        return toAjax(extensionService.deleteUserJob(jobId));
    }

    /**
     * 删除用户所有工作经历
     */
    @SaCheckPermission("system:user:remove")
    @DeleteMapping("/job/user/{userId}")
    public R<Void> deleteUserJobs(@PathVariable Long userId) {
        return toAjax(extensionService.deleteUserJobs(userId));
    }

    // ==================== 学历信息 ====================

    /**
     * 获取用户学历列表
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/degree/list/{userId}")
    public R<List<SysUserDegree>> getUserDegrees(@PathVariable Long userId) {
        return R.ok(extensionService.getUserDegrees(userId));
    }

    /**
     * 获取学历详情
     */
    @SaCheckPermission("system:user:query")
    @GetMapping("/degree/{degreeId}")
    public R<SysUserDegree> getUserDegree(@PathVariable Long degreeId) {
        return R.ok(extensionService.getUserDegree(degreeId));
    }

    /**
     * 新增学历
     */
    @SaCheckPermission("system:user:add")
    @PostMapping("/degree")
    public R<Void> addUserDegree(@Validated @RequestBody SysUserDegree degree) {
        return toAjax(extensionService.addUserDegree(degree));
    }

    /**
     * 更新学历
     */
    @SaCheckPermission("system:user:edit")
    @PutMapping("/degree")
    public R<Void> updateUserDegree(@Validated @RequestBody SysUserDegree degree) {
        return toAjax(extensionService.updateUserDegree(degree));
    }

    /**
     * 删除学历
     */
    @SaCheckPermission("system:user:remove")
    @DeleteMapping("/degree/{degreeId}")
    public R<Void> deleteUserDegree(@PathVariable Long degreeId) {
        return toAjax(extensionService.deleteUserDegree(degreeId));
    }

    /**
     * 删除用户所有学历
     */
    @SaCheckPermission("system:user:remove")
    @DeleteMapping("/degree/user/{userId}")
    public R<Void> deleteUserDegrees(@PathVariable Long userId) {
        return toAjax(extensionService.deleteUserDegrees(userId));
    }

    // ==================== 紧急联系人 ====================

    /**
     * 获取用户联系人列表
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/contact/list/{userId}")
    public R<List<SysUserContact>> getUserContacts(@PathVariable Long userId) {
        return R.ok(extensionService.getUserContacts(userId));
    }

    /**
     * 获取联系人详情
     */
    @SaCheckPermission("system:user:query")
    @GetMapping("/contact/{contactId}")
    public R<SysUserContact> getUserContact(@PathVariable Long contactId) {
        return R.ok(extensionService.getUserContact(contactId));
    }

    /**
     * 新增联系人
     */
    @SaCheckPermission("system:user:add")
    @PostMapping("/contact")
    public R<Void> addUserContact(@Validated @RequestBody SysUserContact contact) {
        return toAjax(extensionService.addUserContact(contact));
    }

    /**
     * 更新联系人
     */
    @SaCheckPermission("system:user:edit")
    @PutMapping("/contact")
    public R<Void> updateUserContact(@Validated @RequestBody SysUserContact contact) {
        return toAjax(extensionService.updateUserContact(contact));
    }

    /**
     * 删除联系人
     */
    @SaCheckPermission("system:user:remove")
    @DeleteMapping("/contact/{contactId}")
    public R<Void> deleteUserContact(@PathVariable Long contactId) {
        return toAjax(extensionService.deleteUserContact(contactId));
    }

    /**
     * 删除用户所有联系人
     */
    @SaCheckPermission("system:user:remove")
    @DeleteMapping("/contact/user/{userId}")
    public R<Void> deleteUserContacts(@PathVariable Long userId) {
        return toAjax(extensionService.deleteUserContacts(userId));
    }

    // ==================== 个人中心：当前登录用户 ====================

    /**
     * 当前登录用户获取自己的档案扩展信息（企业微信「我的 → 个人信息」）
     * <p>刻意不挂 system:user:list 等功能权限：任何登录用户都应能读自己的档案，
     * 且路径只返回登录态对应用户，不接受 userId 入参。
     */
    @GetMapping("/me")
    public R<SysUserExtension> getMyExtension() {
        return R.ok(extensionService.getUserExtension(LoginHelper.getUserId()));
    }

    /**
     * 当前登录用户保存自己的档案扩展信息（只更新非 null 字段，详见 Service）
     * <p>userId 一律取自登录态并覆盖请求体，防止前端传他人 userId 造成水平越权。
     */
    @PutMapping("/me")
    public R<Void> saveMyExtension(@RequestBody SysUserExtension extension) {
        extension.setUserId(LoginHelper.getUserId());
        return toAjax(extensionService.saveMyExtension(extension));
    }

    // ==================== 用户扩展信息 ====================

    /**
     * 获取用户扩展信息
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/{userId}")
    public R<SysUserExtension> getUserExtension(@PathVariable Long userId) {
        return R.ok(extensionService.getUserExtension(userId));
    }

    /**
     * 保存用户扩展信息（存在则更新，不存在则插入）
     */
    @SaCheckPermission("system:user:edit")
    @PostMapping
    public R<Void> saveUserExtension(@Validated @RequestBody SysUserExtension extension) {
        return toAjax(extensionService.saveUserExtension(extension));
    }

    /**
     * 更新用户扩展信息
     */
    @SaCheckPermission("system:user:edit")
    @PutMapping
    public R<Void> updateUserExtension(@Validated @RequestBody SysUserExtension extension) {
        return toAjax(extensionService.updateUserExtension(extension));
    }

    /**
     * 删除用户扩展信息
     */
    @SaCheckPermission("system:user:remove")
    @DeleteMapping("/{userId}")
    public R<Void> deleteUserExtension(@PathVariable Long userId) {
        return toAjax(extensionService.deleteUserExtension(userId));
    }

    /**
     * 批量删除用户扩展信息
     */
    @SaCheckPermission("system:user:remove")
    @DeleteMapping("/batch")
    public R<Void> deleteUserExtensions(@RequestBody List<Long> userIds) {
        return toAjax(extensionService.deleteUserExtensions(userIds));
    }

    /**
     * 根据员工状态查询用户
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/employee/status/{employeeStatus}")
    public R<List<SysUserExtension>> getByEmployeeStatus(@PathVariable String employeeStatus) {
        return R.ok(extensionService.getByEmployeeStatus(employeeStatus));
    }

    /**
     * 统一响应转换
     */
    private R<Void> toAjax(boolean result) {
        return result ? R.ok("success") : R.fail("operation failed");
    }
}

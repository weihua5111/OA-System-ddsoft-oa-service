package org.flowengine.web.service;

import cn.hutool.crypto.digest.BCrypt;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.domain.event.AiEventOutbox;
import org.flowengine.domain.event.AiEventOutbox.OutboxMessage;
import org.flowengine.system.domain.bo.SysDeptBo;
import org.flowengine.system.domain.bo.SysPostBo;
import org.flowengine.system.domain.bo.SysRoleBo;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.domain.SysUserRole;
import org.flowengine.system.domain.vo.SysDeptVo;
import org.flowengine.system.domain.vo.SysPostVo;
import org.flowengine.system.domain.vo.SysRoleVo;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.service.ISysDeptService;
import org.flowengine.system.service.ISysPostService;
import org.flowengine.system.service.ISysRoleService;
import org.flowengine.system.service.ISysTenantService;
import org.flowengine.system.service.ISysUserService;
import org.flowengine.system.service.OrgGovernanceActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 组织/部门/岗位/用户/角色 Action Mesh 实现（D0-02-01）。 */
@Service
public class OrgGovernanceActionService implements OrgGovernanceActionPort {

    private static final ObjectMapper OUTBOX_MAPPER = new ObjectMapper().registerModule(new JavaTimeModule());

    private final ISysDeptService deptService;
    private final ISysPostService postService;
    private final ISysUserService userService;
    private final ISysRoleService roleService;
    private final ISysTenantService tenantService;
    private final ObjectProvider<AiEventOutbox> outboxProvider;

    public OrgGovernanceActionService(ISysDeptService deptService, ISysPostService postService,
                                      ISysUserService userService, ISysRoleService roleService,
                                      ISysTenantService tenantService, ObjectProvider<AiEventOutbox> outboxProvider) {
        this.deptService = deptService;
        this.postService = postService;
        this.userService = userService;
        this.roleService = roleService;
        this.tenantService = tenantService;
        this.outboxProvider = outboxProvider;
    }

    // ---------- Dept ----------

    @Override
    public SysDeptVo queryDept(Long deptId) {
        Operator op = authorize("system:dept:query");
        deptService.checkDeptDataScope(deptId);
        return deptService.selectDeptById(deptId);
    }

    @Override
    public List<SysDeptVo> listDept(SysDeptBo bo) {
        authorize("system:dept:list");
        return deptService.selectDeptList(bo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createDept(SysDeptBo bo) {
        Operator op = authorize("system:dept:add");
        if (!deptService.checkDeptNameUnique(bo)) {
            throw new ServiceException("新增部门'" + bo.getDeptName() + "'失败，部门名称已存在");
        }
        if (deptService.insertDept(bo) <= 0) {
            throw new ServiceException("新增部门失败");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("deptId", bo.getDeptId());
        after.put("deptName", bo.getDeptName());
        after.put("parentId", bo.getParentId());
        appendOutbox("DeptCreated", "Dept", String.valueOf(bo.getDeptId()), op, after);
        return result(true, "deptId", bo.getDeptId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateDept(SysDeptBo bo) {
        Operator op = authorize("system:dept:edit");
        Long deptId = bo.getDeptId();
        deptService.checkDeptDataScope(deptId);
        if (!deptService.checkDeptNameUnique(bo)) {
            throw new ServiceException("修改部门'" + bo.getDeptName() + "'失败，部门名称已存在");
        }
        if (deptId.equals(bo.getParentId())) {
            throw new ServiceException("修改部门'" + bo.getDeptName() + "'失败，上级部门不能是自己");
        }
        if (SystemConstants.DISABLE.equals(bo.getStatus())) {
            if (deptService.selectNormalChildrenDeptById(deptId) > 0) {
                throw new ServiceException("该部门包含未停用的子部门!");
            }
            if (deptService.checkDeptExistUser(deptId)) {
                throw new ServiceException("该部门下存在已分配用户，不能禁用!");
            }
        }
        if (deptService.updateDept(bo) <= 0) {
            throw new ServiceException("修改部门失败");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("deptId", deptId);
        after.put("deptName", bo.getDeptName());
        after.put("parentId", bo.getParentId());
        appendOutbox("DeptUpdated", "Dept", String.valueOf(deptId), op, after);
        return result(true, "deptId", deptId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteDept(Long deptId) {
        Operator op = authorize("system:dept:remove");
        if (SystemConstants.DEFAULT_DEPT_ID.equals(deptId)) {
            throw new ServiceException("默认部门,不允许删除");
        }
        if (deptService.hasChildByDeptId(deptId)) {
            throw new ServiceException("存在下级部门,不允许删除");
        }
        if (deptService.checkDeptExistUser(deptId)) {
            throw new ServiceException("部门存在用户,不允许删除");
        }
        if (postService.countPostByDeptId(deptId) > 0) {
            throw new ServiceException("部门存在岗位,不允许删除");
        }
        deptService.checkDeptDataScope(deptId);
        if (deptService.deleteDeptById(deptId) <= 0) {
            throw new ServiceException("删除部门失败");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("deptId", deptId);
        appendOutbox("DeptDeleted", "Dept", String.valueOf(deptId), op, after);
        return result(true, "deptId", deptId);
    }

    // ---------- Post ----------

    @Override
    public SysPostVo queryPost(Long postId) {
        authorize("system:post:query");
        return postService.selectPostById(postId);
    }

    @Override
    public List<SysPostVo> listPost(SysPostBo bo) {
        authorize("system:post:list");
        return postService.selectPostList(bo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createPost(SysPostBo bo) {
        Operator op = authorize("system:post:add");
        if (!postService.checkPostNameUnique(bo)) {
            throw new ServiceException("新增岗位'" + bo.getPostName() + "'失败，岗位名称已存在");
        }
        if (!postService.checkPostCodeUnique(bo)) {
            throw new ServiceException("新增岗位'" + bo.getPostName() + "'失败，岗位编码已存在");
        }
        if (postService.insertPost(bo) <= 0) {
            throw new ServiceException("新增岗位失败");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("postId", bo.getPostId());
        after.put("postName", bo.getPostName());
        after.put("postCode", bo.getPostCode());
        appendOutbox("PostCreated", "Post", String.valueOf(bo.getPostId()), op, after);
        return result(true, "postId", bo.getPostId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updatePost(SysPostBo bo) {
        Operator op = authorize("system:post:edit");
        if (!postService.checkPostNameUnique(bo)) {
            throw new ServiceException("修改岗位'" + bo.getPostName() + "'失败，岗位名称已存在");
        }
        if (!postService.checkPostCodeUnique(bo)) {
            throw new ServiceException("修改岗位'" + bo.getPostName() + "'失败，岗位编码已存在");
        }
        if (SystemConstants.DISABLE.equals(bo.getStatus()) && postService.countUserPostById(bo.getPostId()) > 0) {
            throw new ServiceException("该岗位下存在已分配用户，不能禁用!");
        }
        if (postService.updatePost(bo) <= 0) {
            throw new ServiceException("修改岗位失败");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("postId", bo.getPostId());
        after.put("postName", bo.getPostName());
        after.put("postCode", bo.getPostCode());
        appendOutbox("PostUpdated", "Post", String.valueOf(bo.getPostId()), op, after);
        return result(true, "postId", bo.getPostId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deletePosts(List<Long> postIds) {
        Operator op = authorize("system:post:remove");
        if (postService.deletePostByIds(postIds) <= 0) {
            throw new ServiceException("删除岗位失败");
        }
        for (Long postId : postIds) {
            Map<String, Object> after = new LinkedHashMap<>();
            after.put("postId", postId);
            appendOutbox("PostDeleted", "Post", String.valueOf(postId), op, after);
        }
        return result(true, "deleted", postIds);
    }

    // ---------- User ----------

    @Override
    public SysUserVo queryUser(Long userId) {
        authorize("system:user:query");
        userService.checkUserDataScope(userId);
        return userService.selectUserById(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createUser(SysUserBo bo) {
        Operator op = authorize("system:user:add");
        deptService.checkDeptDataScope(bo.getDeptId());
        if (!userService.checkUserNameUnique(bo)) {
            throw new ServiceException("新增用户'" + bo.getUserName() + "'失败，登录账号已存在");
        }
        if (bo.getPhonenumber() != null && !bo.getPhonenumber().isEmpty() && !userService.checkPhoneUnique(bo)) {
            throw new ServiceException("新增用户'" + bo.getUserName() + "'失败，手机号码已存在");
        }
        if (bo.getEmail() != null && !bo.getEmail().isEmpty() && !userService.checkEmailUnique(bo)) {
            throw new ServiceException("新增用户'" + bo.getUserName() + "'失败，邮箱账号已存在");
        }
        if (!tenantService.checkAccountBalance(op.tenantId())) {
            throw new ServiceException("当前租户下用户名额不足，请联系管理员");
        }
        bo.setPassword(BCrypt.hashpw(bo.getPassword()));
        if (userService.insertUser(bo) <= 0) {
            throw new ServiceException("新增用户失败");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("userId", bo.getUserId());
        after.put("userName", bo.getUserName());
        after.put("deptId", bo.getDeptId());
        appendOutbox("UserCreated", "User", String.valueOf(bo.getUserId()), op, after);
        return result(true, "userId", bo.getUserId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateUser(SysUserBo bo) {
        Operator op = authorize("system:user:edit");
        userService.checkUserAllowed(bo.getUserId());
        userService.checkUserDataScope(bo.getUserId());
        deptService.checkDeptDataScope(bo.getDeptId());
        if (!userService.checkUserNameUnique(bo)) {
            throw new ServiceException("修改用户'" + bo.getUserName() + "'失败，登录账号已存在");
        }
        if (bo.getPhonenumber() != null && !bo.getPhonenumber().isEmpty() && !userService.checkPhoneUnique(bo)) {
            throw new ServiceException("修改用户'" + bo.getUserName() + "'失败，手机号码已存在");
        }
        if (bo.getEmail() != null && !bo.getEmail().isEmpty() && !userService.checkEmailUnique(bo)) {
            throw new ServiceException("修改用户'" + bo.getUserName() + "'失败，邮箱账号已存在");
        }
        if (userService.updateUser(bo) <= 0) {
            throw new ServiceException("修改用户失败");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("userId", bo.getUserId());
        after.put("userName", bo.getUserName());
        appendOutbox("UserUpdated", "User", String.valueOf(bo.getUserId()), op, after);
        return result(true, "userId", bo.getUserId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteUsers(Long[] userIds) {
        Operator op = authorize("system:user:remove");
        Long current = LoginHelper.getUserId();
        if (userIds != null) {
            for (Long id : userIds) {
                if (id != null && id.equals(current)) {
                    throw new ServiceException("当前用户不能删除");
                }
            }
        }
        if (userService.deleteUserByIds(userIds) <= 0) {
            throw new ServiceException("删除用户失败");
        }
        if (userIds != null) {
            for (Long userId : userIds) {
                Map<String, Object> after = new LinkedHashMap<>();
                after.put("userId", userId);
                appendOutbox("UserDeleted", "User", String.valueOf(userId), op, after);
            }
        }
        return result(true, "deleted", userIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> changeUserStatus(Long userId, String status) {
        Operator op = authorize("system:user:edit");
        userService.checkUserAllowed(userId);
        userService.checkUserDataScope(userId);
        if (userService.updateUserStatus(userId, status) <= 0) {
            throw new ServiceException("修改用户状态失败");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("userId", userId);
        after.put("status", status);
        appendOutbox("UserStatusChanged", "User", String.valueOf(userId), op, after);
        return result(true, "userId", userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> resetUserPwd(Long userId, String rawPassword) {
        Operator op = authorize("system:user:resetPwd");
        userService.checkUserAllowed(userId);
        userService.checkUserDataScope(userId);
        if (userService.resetUserPwd(userId, BCrypt.hashpw(rawPassword)) <= 0) {
            throw new ServiceException("重置密码失败");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("userId", userId);
        appendOutbox("UserPasswordReset", "User", String.valueOf(userId), op, after);
        return result(true, "userId", userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> grantUserRoles(Long userId, Long[] roleIds) {
        Operator op = authorize("system:user:edit");
        userService.checkUserDataScope(userId);
        userService.insertUserAuth(userId, roleIds);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("userId", userId);
        after.put("roleIds", roleIds);
        appendOutbox("UserRolesGranted", "User", String.valueOf(userId), op, after);
        return result(true, "userId", userId);
    }

    // ---------- Role ----------

    @Override
    public SysRoleVo queryRole(Long roleId) {
        authorize("system:role:query");
        return roleService.selectRoleById(roleId);
    }

    @Override
    public List<SysRoleVo> listRole(SysRoleBo bo) {
        authorize("system:role:list");
        return roleService.selectRoleList(bo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createRole(SysRoleBo bo) {
        Operator op = authorize("system:role:add");
        roleService.checkRoleAllowed(bo);
        if (!roleService.checkRoleNameUnique(bo)) {
            throw new ServiceException("新增角色'" + bo.getRoleName() + "'失败，角色名称已存在");
        }
        if (!roleService.checkRoleKeyUnique(bo)) {
            throw new ServiceException("新增角色'" + bo.getRoleName() + "'失败，角色权限已存在");
        }
        if (roleService.insertRole(bo) <= 0) {
            throw new ServiceException("新增角色失败");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("roleId", bo.getRoleId());
        after.put("roleName", bo.getRoleName());
        after.put("roleKey", bo.getRoleKey());
        appendOutbox("RoleCreated", "Role", String.valueOf(bo.getRoleId()), op, after);
        return result(true, "roleId", bo.getRoleId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateRole(SysRoleBo bo) {
        Operator op = authorize("system:role:edit");
        roleService.checkRoleAllowed(bo);
        roleService.checkRoleDataScope(bo.getRoleId());
        if (!roleService.checkRoleNameUnique(bo)) {
            throw new ServiceException("修改角色'" + bo.getRoleName() + "'失败，角色名称已存在");
        }
        if (!roleService.checkRoleKeyUnique(bo)) {
            throw new ServiceException("修改角色'" + bo.getRoleName() + "'失败，角色权限已存在");
        }
        if (roleService.updateRole(bo) <= 0) {
            throw new ServiceException("修改角色'" + bo.getRoleName() + "'失败，请联系管理员");
        }
        roleService.cleanOnlineUserByRole(bo.getRoleId());
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("roleId", bo.getRoleId());
        after.put("roleName", bo.getRoleName());
        appendOutbox("RoleUpdated", "Role", String.valueOf(bo.getRoleId()), op, after);
        return result(true, "roleId", bo.getRoleId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteRoles(List<Long> roleIds) {
        Operator op = authorize("system:role:remove");
        if (roleService.deleteRoleByIds(roleIds) <= 0) {
            throw new ServiceException("删除角色失败");
        }
        for (Long roleId : roleIds) {
            Map<String, Object> after = new LinkedHashMap<>();
            after.put("roleId", roleId);
            appendOutbox("RoleDeleted", "Role", String.valueOf(roleId), op, after);
        }
        return result(true, "deleted", roleIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> changeRoleStatus(Long roleId, String status) {
        Operator op = authorize("system:role:edit");
        SysRoleBo probe = new SysRoleBo();
        probe.setRoleId(roleId);
        probe.setStatus(status);
        roleService.checkRoleAllowed(probe);
        roleService.checkRoleDataScope(roleId);
        if (roleService.updateRoleStatus(roleId, status) <= 0) {
            throw new ServiceException("修改角色状态失败");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("roleId", roleId);
        after.put("status", status);
        appendOutbox("RoleStatusChanged", "Role", String.valueOf(roleId), op, after);
        return result(true, "roleId", roleId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveRoleDataScope(SysRoleBo bo) {
        Operator op = authorize("system:role:edit");
        roleService.checkRoleAllowed(bo);
        roleService.checkRoleDataScope(bo.getRoleId());
        if (roleService.authDataScope(bo) <= 0) {
            throw new ServiceException("修改数据权限失败");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("roleId", bo.getRoleId());
        after.put("dataScope", bo.getDataScope());
        appendOutbox("RoleDataScopeChanged", "Role", String.valueOf(bo.getRoleId()), op, after);
        return result(true, "roleId", bo.getRoleId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> grantRoleUsers(Long roleId, Long[] userIds) {
        Operator op = authorize("system:role:edit");
        roleService.checkRoleDataScope(roleId);
        roleService.insertAuthUsers(roleId, userIds);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("roleId", roleId);
        after.put("userIds", userIds);
        appendOutbox("RoleUsersGranted", "Role", String.valueOf(roleId), op, after);
        return result(true, "roleId", roleId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> cancelRoleUsers(Long roleId, Long[] userIds) {
        Operator op = authorize("system:role:edit");
        roleService.checkRoleDataScope(roleId);
        roleService.deleteAuthUsers(roleId, userIds);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("roleId", roleId);
        after.put("userIds", userIds);
        appendOutbox("RoleUsersRevoked", "Role", String.valueOf(roleId), op, after);
        return result(true, "roleId", roleId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> cancelRoleUser(SysUserRole userRole) {
        Operator op = authorize("system:role:edit");
        if (userRole != null && userRole.getRoleId() != null) {
            roleService.checkRoleDataScope(userRole.getRoleId());
        }
        roleService.deleteAuthUser(userRole);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("roleId", userRole == null ? null : userRole.getRoleId());
        after.put("userId", userRole == null ? null : userRole.getUserId());
        appendOutbox("RoleUsersRevoked", "Role", String.valueOf(after.get("roleId")), op, after);
        return result(true, "roleId", after.get("roleId"));
    }

    // ---------- Guard & Event ----------

    private Operator authorize(String permission) {
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            throw new ServiceException("[ORG_FORBIDDEN] 需要登录用户身份");
        }
        if (!LoginHelper.isSuperAdmin(userId)) {
            Set<String> permissions = null;
            try {
                LoginUser loginUser = LoginHelper.getLoginUser();
                permissions = loginUser == null ? null : loginUser.getMenuPermission();
            } catch (Exception ignore) {
                permissions = null;
            }
            if (permissions == null || !permissions.contains(permission)) {
                throw new ServiceException("[ORG_FORBIDDEN] 缺少权限 " + permission);
            }
        }
        return new Operator(userId, TenantIsolationGuard.requireTenantId());
    }

    private void appendOutbox(String eventType, String aggregateType, String aggregateId, Operator op,
                              Map<String, Object> data) {
        AiEventOutbox outbox = outboxProvider == null ? null : outboxProvider.getIfAvailable();
        if (outbox == null) {
            // 20261228 修复：与 CAROUSEL/APP_ADMIN/SETTINGS 同口径 fail-closed，Outbox 缺失时拒绝写操作，避免事件静默丢失
            throw new ServiceException("[ORG_OUTBOX_UNAVAILABLE] Outbox 未装配，写操作拒绝提交");
        }
        String eventId = UUID.randomUUID().toString();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", eventId);
        payload.put("event", eventType);
        payload.put("occurredAt", Instant.now().toString());
        payload.put("tenantId", op.tenantId());
        payload.put("aggregateId", aggregateId);
        payload.put("operatorId", op.userId());
        payload.put("operatorTenantId", op.tenantId());
        payload.put("correlationId", UUID.randomUUID().toString());
        payload.putAll(data);
        String json;
        try {
            json = OUTBOX_MAPPER.writeValueAsString(payload);
        } catch (Exception e) {
            throw new IllegalStateException("组织治理事件序列化失败: " + eventType, e);
        }
        outbox.append(new OutboxMessage(eventId, eventType, aggregateType, aggregateId,
                op.tenantId(), aggregateType.toLowerCase() + ":" + aggregateId, json));
    }

    private static Map<String, Object> result(Object... items) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (items.length > 0) {
            out.put("success", items[0]);
        }
        for (int i = 1; i + 1 < items.length; i += 2) {
            out.put(String.valueOf(items[i]), items[i + 1]);
        }
        return out;
    }

    private record Operator(Long userId, String tenantId) {
    }
}

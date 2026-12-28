package org.flowengine.web.service;

import org.flowengine.system.domain.bo.SysDeptBo;
import org.flowengine.system.domain.bo.SysPostBo;
import org.flowengine.system.domain.bo.SysRoleBo;
import org.flowengine.system.domain.bo.SysTenantBo;
import org.flowengine.system.domain.bo.SysTenantPackageBo;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.service.OrgGovernanceActionPort;
import org.flowengine.system.service.TenantGovernanceActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 组织治理 / 平台治理 Action 执行扩展（org.* 19 条 + platform.* 8 条写动作，
 * 以及 org.* / platform.* 12 条只读查询动作）。
 *
 * <p>写动作：仅负责动作码精确分派、入参 Map → BO 字段映射、委派既有 {@link OrgGovernanceActionPort} /
 * {@link TenantGovernanceActionPort} 领域服务。权限、Schema、风险、HITL、幂等、审计与事件 Outbox
 * 均由 Action Gateway 闸门统一承担；本类不直写任何 SQL/业务表，也不吞异常或伪造成功。</p>
 *
 * <p>只读动作：委派 {@link OrgPlatformReadActionService} 做参数化 JDBC 查询，严格按传入的
 * tenantId 过滤（{@code platform.tenant.query} 为平台级跨租户读，但仍要求租户上下文非空）。</p>
 *
 * <p>入参约定：单对象/删除/状态类动作优先读取具体字段名（deptId/postId/roleId/userId），
 * 缺失时回退 {@code id}；数量型字段同时接受数字与数字字符串；ID 列表同时接受 JSON 数组与逗号分隔字符串。</p>
 */
@Component
public class OrgPlatformActionExtension implements ActionExecutorExtension {

    /** 本扩展负责的 27 个写动作码。 */
    private static final Set<String> WRITE_ACTIONS = Set.of(
            "org.dept.create", "org.dept.update", "org.dept.delete",
            "org.position.create", "org.position.update", "org.position.delete",
            "org.role.create", "org.role.update", "org.role.delete", "org.role.status",
            "org.role.data-scope", "org.role.auth-user.grant", "org.role.auth-user.revoke",
            "org.user.create", "org.user.update", "org.user.delete", "org.user.status",
            "org.user.reset-password", "org.user.role.grant",
            "platform.tenant.create", "platform.tenant.update", "platform.tenant.status", "platform.tenant.switch",
            "platform.package.save", "platform.package.status", "platform.package.sync",
            "platform.quota.update");

    /** 本扩展负责的 12 个组织域 / 平台域只读查询动作码。 */
    private static final Set<String> READ_ACTIONS = Set.of(
            "org.dept.query", "org.dept.list", "org.tree.query", "org.position.query", "org.post.list",
            "org.role.query", "org.user.query", "org.user.detail", "org.user.search", "org.user.role.query",
            "platform.tenant.query", "platform.quota.get");

    private static final DateTimeFormatter SPACE_SECONDS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter SPACE_MINUTES = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ObjectProvider<OrgGovernanceActionPort> orgPorts;
    private final ObjectProvider<TenantGovernanceActionPort> tenantPorts;
    private final OrgPlatformReadActionService readService;

    @Autowired
    public OrgPlatformActionExtension(ObjectProvider<OrgGovernanceActionPort> orgPorts,
                                      ObjectProvider<TenantGovernanceActionPort> tenantPorts,
                                      OrgPlatformReadActionService readService) {
        this.orgPorts = orgPorts;
        this.tenantPorts = tenantPorts;
        this.readService = readService;
    }

    /** 兼容既有仅装配写端口的调用方（只读动作将显式失败）。 */
    public OrgPlatformActionExtension(ObjectProvider<OrgGovernanceActionPort> orgPorts,
                                      ObjectProvider<TenantGovernanceActionPort> tenantPorts) {
        this(orgPorts, tenantPorts, null);
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && (WRITE_ACTIONS.contains(actionCode) || READ_ACTIONS.contains(actionCode));
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        return switch (actionCode) {
            // ---------- 只读查询（org.* / platform.*） ----------
            case "org.dept.query" -> reads(actionCode).queryDept(tenantId, a);
            case "org.dept.list" -> reads(actionCode).listDept(tenantId, a);
            case "org.tree.query" -> reads(actionCode).queryTree(tenantId, a);
            case "org.position.query" -> reads(actionCode).queryPosition(tenantId, a);
            case "org.post.list" -> reads(actionCode).listPost(tenantId, a);
            case "org.role.query" -> reads(actionCode).queryRole(tenantId, a);
            case "org.user.query" -> reads(actionCode).queryUser(tenantId, a);
            case "org.user.detail" -> reads(actionCode).getUserDetail(tenantId, a);
            case "org.user.search" -> reads(actionCode).searchUser(tenantId, a);
            case "org.user.role.query" -> reads(actionCode).queryUserRoles(tenantId, userId, a);
            case "platform.tenant.query" -> reads(actionCode).queryTenant(tenantId, a);
            case "platform.quota.get" -> reads(actionCode).getQuota(tenantId, a);

            // ---------- org.dept ----------
            case "org.dept.create" -> org().createDept(deptBo(actionCode, a, false));
            case "org.dept.update" -> org().updateDept(deptBo(actionCode, a, true));
            case "org.dept.delete" -> org().deleteDept(reqId(actionCode, a, "deptId"));

            // ---------- org.position ----------
            case "org.position.create" -> org().createPost(postBo(actionCode, a, false));
            case "org.position.update" -> org().updatePost(postBo(actionCode, a, true));
            case "org.position.delete" -> org().deletePosts(reqIdList(actionCode, a, "postIds", "postId"));

            // ---------- org.role ----------
            case "org.role.create" -> org().createRole(roleBo(actionCode, a, false));
            case "org.role.update" -> org().updateRole(roleBo(actionCode, a, true));
            case "org.role.delete" -> org().deleteRoles(reqIdList(actionCode, a, "roleIds", "roleId"));
            case "org.role.status" -> org().changeRoleStatus(reqId(actionCode, a, "roleId"),
                    reqStatus(actionCode, a, "status"));
            case "org.role.data-scope" -> org().saveRoleDataScope(roleDataScopeBo(actionCode, a));
            case "org.role.auth-user.grant" -> org().grantRoleUsers(reqId(actionCode, a, "roleId"),
                    reqLongArray(actionCode, a, "userIds", "ids"));
            case "org.role.auth-user.revoke" -> org().cancelRoleUsers(reqId(actionCode, a, "roleId"),
                    reqLongArray(actionCode, a, "userIds", "ids"));

            // ---------- org.user ----------
            case "org.user.create" -> org().createUser(userBo(actionCode, a, false));
            case "org.user.update" -> org().updateUser(userBo(actionCode, a, true));
            case "org.user.delete" -> org().deleteUsers(reqIdArray(actionCode, a, "userIds", "userId"));
            case "org.user.status" -> org().changeUserStatus(reqId(actionCode, a, "userId"),
                    reqStatus(actionCode, a, "status"));
            case "org.user.reset-password" -> org().resetUserPwd(reqId(actionCode, a, "userId"),
                    reqStr(actionCode, a, "rawPassword", "password"));
            case "org.user.role.grant" -> org().grantUserRoles(reqId(actionCode, a, "userId"),
                    reqLongArray(actionCode, a, "roleIds", "ids"));

            // ---------- platform.tenant / package / quota ----------
            case "platform.tenant.create" -> tenant().createTenant(tenantBo(actionCode, a, true));
            case "platform.tenant.update" -> tenant().updateTenant(tenantBo(actionCode, a, false));
            case "platform.tenant.status" -> tenant().changeTenantStatus(tenantStatusBo(actionCode, a));
            case "platform.tenant.switch" -> tenant().switchTenant(tenantSwitchId(actionCode, a));
            case "platform.package.save" -> tenant().savePackage(packageBo(actionCode, a, false));
            case "platform.package.status" -> tenant().changePackageStatus(packageBo(actionCode, a, true));
            case "platform.package.sync" -> tenant().syncTenantPackage(
                    reqStr(actionCode, a, "tenantId"),
                    reqLongOrId(actionCode, a, "packageId"));
            case "platform.quota.update" -> tenant().updateQuota(
                    reqStr(actionCode, a, "tenantId"),
                    optLong(actionCode, a, "maxUsers"),
                    optLong(actionCode, a, "maxStorageMb"),
                    optLong(actionCode, a, "monthlyAiTokens"),
                    optInt(actionCode, a, "rateLimitPerMinute"));
            default -> throw new IllegalStateException("[ACTION_EXECUTOR_NOT_WIRED] 扩展不支持该 Action: " + actionCode);
        };
    }

    private OrgPlatformReadActionService reads(String actionCode) {
        if (readService == null) {
            throw new IllegalStateException("[ORG_READ_SERVICE_MISSING] OrgPlatformReadActionService 未装配，只读 Action 不可用: "
                    + actionCode);
        }
        return readService;
    }

    private OrgGovernanceActionPort org() {
        OrgGovernanceActionPort port = orgPorts == null ? null : orgPorts.getIfAvailable();
        if (port == null) {
            throw new IllegalStateException("[ORG_ACTION_PORT_MISSING] OrgGovernanceActionPort 未装配，组织治理 Action 不可用");
        }
        return port;
    }

    private TenantGovernanceActionPort tenant() {
        TenantGovernanceActionPort port = tenantPorts == null ? null : tenantPorts.getIfAvailable();
        if (port == null) {
            throw new IllegalStateException("[TENANT_ACTION_PORT_MISSING] TenantGovernanceActionPort 未装配，平台治理 Action 不可用");
        }
        return port;
    }

    // ---------------- BO mapping ----------------

    private static SysDeptBo deptBo(String action, Map<String, Object> a, boolean update) {
        SysDeptBo bo = new SysDeptBo();
        if (update) {
            bo.setDeptId(reqId(action, a, "deptId"));
            bo.setDeptName(optStr(a, "deptName"));
            bo.setOrderNum(optInt(action, a, "orderNum"));
        } else {
            bo.setDeptId(optLong(action, a, "deptId"));
            bo.setDeptName(reqStr(action, a, "deptName"));
            bo.setOrderNum(reqInt(action, a, "orderNum"));
        }
        bo.setParentId(optLong(action, a, "parentId"));
        bo.setDeptCode(optStr(a, "deptCode"));
        bo.setDeptLevel(optInt(action, a, "deptLevel"));
        bo.setDeptCategory(optStr(a, "deptCategory"));
        bo.setLeader(optLong(action, a, "leader"));
        bo.setDeputyLeader(optStr(a, "deputyLeader"));
        bo.setClerk(optStr(a, "clerk"));
        bo.setPhone(optStr(a, "phone"));
        bo.setEmail(optStr(a, "email"));
        bo.setAddress(optStr(a, "address"));
        bo.setStatus(statusValue(action, a, "status"));
        bo.setIsEnable(optStr(a, "isEnable"));
        bo.setIsApprove(optStr(a, "isApprove"));
        bo.setApprovers(optStr(a, "approvers"));
        bo.setBelongDeptId(optLong(action, a, "belongDeptId"));
        return bo;
    }

    private static SysPostBo postBo(String action, Map<String, Object> a, boolean update) {
        SysPostBo bo = new SysPostBo();
        if (update) {
            bo.setPostId(reqId(action, a, "postId"));
            bo.setDeptId(optLong(action, a, "deptId"));
            bo.setPostCode(optStr(a, "postCode"));
            bo.setPostName(optStr(a, "postName"));
            bo.setPostSort(optInt(action, a, "postSort"));
        } else {
            bo.setPostId(optLong(action, a, "postId"));
            bo.setDeptId(reqLong(action, a, "deptId"));
            bo.setPostCode(reqStr(action, a, "postCode"));
            bo.setPostName(reqStr(action, a, "postName"));
            bo.setPostSort(reqInt(action, a, "postSort"));
        }
        bo.setBelongDeptId(optLong(action, a, "belongDeptId"));
        bo.setPostCategory(optStr(a, "postCategory"));
        bo.setRemark(optStr(a, "remark"));
        String status = statusValue(action, a, "status");
        // sys_post.status 为 NOT NULL，新增缺省置为正常状态
        if (status == null && !update) {
            status = "0";
        }
        bo.setStatus(status);
        return bo;
    }

    private static SysRoleBo roleBo(String action, Map<String, Object> a, boolean update) {
        SysRoleBo bo = new SysRoleBo();
        if (update) {
            bo.setRoleId(reqId(action, a, "roleId"));
            bo.setRoleName(optStr(a, "roleName"));
            bo.setRoleKey(optStr(a, "roleKey"));
            bo.setRoleSort(optInt(action, a, "roleSort"));
        } else {
            bo.setRoleId(optLong(action, a, "roleId"));
            bo.setRoleName(reqStr(action, a, "roleName"));
            bo.setRoleKey(reqStr(action, a, "roleKey"));
            bo.setRoleSort(reqInt(action, a, "roleSort"));
        }
        bo.setDataScope(optStr(a, "dataScope"));
        bo.setMenuCheckStrictly(optBool(action, a, "menuCheckStrictly"));
        bo.setDeptCheckStrictly(optBool(action, a, "deptCheckStrictly"));
        bo.setRemark(optStr(a, "remark"));
        String status = statusValue(action, a, "status");
        if (status == null && !update) {
            status = "0";
        }
        bo.setStatus(status);
        Long[] menuIds = optLongArray(action, a, "menuIds");
        if (update) {
            // SysRoleServiceImpl.updateRole 会按 menuIds 重建角色菜单关联：缺省传空数组会误清空授权，
            // 因此更新动作要求显式传入当前/目标菜单组（空数组表示清空）。
            if (menuIds == null) {
                throw missing(action, "menuIds");
            }
            bo.setMenuIds(menuIds);
        } else {
            // insertRoleMenu 直接遍历 menuIds，null 会 NPE；新增缺省为空数组
            bo.setMenuIds(menuIds == null ? new Long[0] : menuIds);
        }
        return bo;
    }

    private static SysRoleBo roleDataScopeBo(String action, Map<String, Object> a) {
        SysRoleBo bo = new SysRoleBo();
        bo.setRoleId(reqId(action, a, "roleId"));
        bo.setDataScope(optStr(a, "dataScope"));
        // authDataScope 按 deptIds 重建 sys_role_dept，null 会 NPE；缺省为空数组（清空自定部门）
        Long[] deptIds = optLongArray(action, a, "deptIds");
        bo.setDeptIds(deptIds == null ? new Long[0] : deptIds);
        bo.setDeptCheckStrictly(optBool(action, a, "deptCheckStrictly"));
        bo.setMenuCheckStrictly(optBool(action, a, "menuCheckStrictly"));
        bo.setRemark(optStr(a, "remark"));
        return bo;
    }

    private static SysUserBo userBo(String action, Map<String, Object> a, boolean update) {
        SysUserBo bo = new SysUserBo();
        if (update) {
            bo.setUserId(reqId(action, a, "userId"));
            bo.setDeptId(optLong(action, a, "deptId"));
            bo.setUserName(optStr(a, "userName"));
            bo.setNickName(optStr(a, "nickName"));
        } else {
            bo.setUserId(optLong(action, a, "userId"));
            bo.setDeptId(optLong(action, a, "deptId"));
            bo.setUserName(reqStr(action, a, "userName"));
            bo.setNickName(reqStr(action, a, "nickName"));
            // OrgGovernanceActionService.createUser 会对密码做 BCrypt，缺失会 NPE
            bo.setPassword(reqStr(action, a, "password", "rawPassword"));
        }
        bo.setUserType(optStr(a, "userType"));
        bo.setEmail(optStr(a, "email"));
        String phone = optStr(a, "phonenumber");
        if (phone == null) {
            phone = optStr(a, "phone");
        }
        bo.setPhonenumber(phone);
        bo.setSex(optStr(a, "sex"));
        bo.setAvatar(optLong(action, a, "avatar"));
        bo.setStatus(statusValue(action, a, "status"));
        bo.setRemark(optStr(a, "remark"));
        Long[] roleIds = optLongArray(action, a, "roleIds");
        if (roleIds != null) {
            bo.setRoleIds(roleIds);
        }
        Long[] postIds = optLongArray(action, a, "postIds");
        if (postIds != null) {
            bo.setPostIds(postIds);
        }
        bo.setRoleId(optLong(action, a, "roleId"));
        bo.setLocale(optStr(a, "locale"));
        bo.setThemeSettings(optStr(a, "themeSettings"));
        bo.setEmployeeNo(optStr(a, "employeeNo"));
        bo.setUserLevel(optInt(action, a, "userLevel"));
        bo.setEducation(optStr(a, "education"));
        bo.setAddress(optStr(a, "address"));
        bo.setIdCard(optStr(a, "idCard"));
        bo.setUserSignature(optStr(a, "userSignature"));
        bo.setWechat(optStr(a, "wechat"));
        bo.setEntryDate(optDate(action, a, "entryDate"));
        bo.setFormalDate(optDate(action, a, "formalDate"));
        bo.setIdCardFront(optLong(action, a, "idCardFront"));
        bo.setIdCardBack(optLong(action, a, "idCardBack"));
        bo.setExtUserType(optStr(a, "extUserType"));
        bo.setMainPostDeptId(optLong(action, a, "mainPostDeptId"));
        bo.setOtherPostDeptIds(optStr(a, "otherPostDeptIds"));
        return bo;
    }

    private static SysTenantBo tenantBo(String action, Map<String, Object> a, boolean create) {
        SysTenantBo bo = new SysTenantBo();
        if (create) {
            bo.setCompanyName(reqStr(action, a, "companyName"));
            // 创建租户会同步创建管理员账号：用户名/密码缺失会在 BCrypt 处 NPE；套餐缺失无法初始化角色
            bo.setUsername(reqStr(action, a, "username"));
            bo.setPassword(reqStr(action, a, "password"));
            bo.setPackageId(reqLong(action, a, "packageId"));
        } else {
            // updateTenant 明确要求租户主键 id 非空
            bo.setId(reqId(action, a, "id"));
            bo.setCompanyName(optStr(a, "companyName"));
            bo.setUsername(optStr(a, "username"));
            bo.setPassword(optStr(a, "password"));
            bo.setPackageId(optLong(action, a, "packageId"));
        }
        bo.setTenantId(optStr(a, "tenantId"));
        bo.setContactUserName(optStr(a, "contactUserName"));
        bo.setContactPhone(optStr(a, "contactPhone"));
        bo.setLicenseNumber(optStr(a, "licenseNumber"));
        bo.setAddress(optStr(a, "address"));
        bo.setDomain(optStr(a, "domain"));
        bo.setIntro(optStr(a, "intro"));
        bo.setRemark(optStr(a, "remark"));
        bo.setExpireTime(optDate(action, a, "expireTime"));
        Long accountCount = optLong(action, a, "accountCount");
        if (accountCount == null) {
            // 契约 schema 中初始用户名额字段名为 maxUsers（-1 不限制），映射到 SysTenantBo.accountCount
            accountCount = optLong(action, a, "maxUsers");
        }
        bo.setAccountCount(accountCount);
        String status = statusValue(action, a, "status");
        if (status == null && create) {
            status = "0";
        }
        bo.setStatus(status);
        return bo;
    }

    private static SysTenantBo tenantStatusBo(String action, Map<String, Object> a) {
        Long id = optLong(action, a, "id");
        String tenantId = optStr(a, "tenantId");
        if (id == null && tenantId == null) {
            throw missing(action, "tenantId");
        }
        SysTenantBo bo = new SysTenantBo();
        bo.setId(id);
        bo.setTenantId(tenantId);
        bo.setStatus(reqStatus(action, a, "status"));
        return bo;
    }

    private static String tenantSwitchId(String action, Map<String, Object> a) {
        String tenantId = optStr(a, "tenantId");
        if (tenantId == null) {
            Long id = optLong(action, a, "id");
            if (id != null) {
                tenantId = String.valueOf(id);
            }
        }
        if (tenantId == null) {
            throw missing(action, "tenantId");
        }
        return tenantId;
    }

    private static SysTenantPackageBo packageBo(String action, Map<String, Object> a, boolean statusOnly) {
        Long packageId = optLong(action, a, "packageId");
        if (packageId == null) {
            packageId = optLong(action, a, "id");
        }
        SysTenantPackageBo bo = new SysTenantPackageBo();
        if (statusOnly) {
            if (packageId == null) {
                throw missing(action, "packageId");
            }
            bo.setPackageId(packageId);
            bo.setStatus(reqStatus(action, a, "status"));
            return bo;
        }
        bo.setPackageId(packageId);
        bo.setPackageName(reqStr(action, a, "packageName"));
        // SysTenantPackageServiceImpl.insertByBo/updateByBo 用 Arrays.asList(menuIds)，null 会 NPE
        Long[] menuIds = optLongArray(action, a, "menuIds");
        bo.setMenuIds(menuIds == null ? new Long[0] : menuIds);
        bo.setRemark(optStr(a, "remark"));
        bo.setMenuCheckStrictly(optBool(action, a, "menuCheckStrictly"));
        String status = statusValue(action, a, "status");
        if (status == null && packageId == null) {
            status = "0";
        }
        bo.setStatus(status);
        return bo;
    }

    // ---------------- arg parsing helpers ----------------

    private static IllegalArgumentException missing(String action, String key) {
        return new IllegalArgumentException("[" + action + "] 缺少必填参数: " + key);
    }

    private static IllegalArgumentException notNumber(String action, String key) {
        return new IllegalArgumentException("[" + action + "] 字段必须为数字: " + key);
    }

    private static String optStr(Map<String, Object> a, String key) {
        Object v = a == null ? null : a.get(key);
        if (v == null) {
            return null;
        }
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    private static String reqStr(String action, Map<String, Object> a, String... keys) {
        for (String key : keys) {
            String s = optStr(a, key);
            if (s != null) {
                return s;
            }
        }
        throw missing(action, keys[0]);
    }

    private static Long toLong(String action, String key, Object raw) {
        if (raw instanceof Number number) {
            if (raw instanceof Double || raw instanceof Float || raw instanceof BigDecimal) {
                try {
                    return new BigDecimal(String.valueOf(raw)).longValueExact();
                } catch (ArithmeticException | NumberFormatException e) {
                    throw notNumber(action, key);
                }
            }
            return number.longValue();
        }
        String s = raw == null ? "" : String.valueOf(raw).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            throw notNumber(action, key);
        }
    }

    private static Long optLong(String action, Map<String, Object> a, String key) {
        Object v = a == null ? null : a.get(key);
        return toLong(action, key, v);
    }

    private static Long reqLong(String action, Map<String, Object> a, String key) {
        Long v = optLong(action, a, key);
        if (v == null) {
            throw missing(action, key);
        }
        return v;
    }

    private static Long reqId(String action, Map<String, Object> a, String primaryKey) {
        Long id = optLong(action, a, primaryKey);
        if (id == null) {
            id = optLong(action, a, "id");
        }
        if (id == null) {
            throw missing(action, primaryKey);
        }
        return id;
    }

    private static Long reqLongOrId(String action, Map<String, Object> a, String primaryKey) {
        return reqId(action, a, primaryKey);
    }

    private static Integer optInt(String action, Map<String, Object> a, String key) {
        Object v = a == null ? null : a.get(key);
        if (v == null) {
            return null;
        }
        if (v instanceof Number number) {
            double d = number.doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d) || d != Math.rint(d)
                    || d < Integer.MIN_VALUE || d > Integer.MAX_VALUE) {
                throw notNumber(action, key);
            }
            return number.intValue();
        }
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw notNumber(action, key);
        }
    }

    private static int reqInt(String action, Map<String, Object> a, String key) {
        Integer v = optInt(action, a, key);
        if (v == null) {
            throw missing(action, key);
        }
        return v;
    }

    private static Boolean optBool(String action, Map<String, Object> a, String key) {
        Object v = a == null ? null : a.get(key);
        if (v == null) {
            return null;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        if (v instanceof Number n) {
            return n.intValue() != 0;
        }
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) {
            return null;
        }
        if ("true".equalsIgnoreCase(s) || "1".equals(s)) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(s) || "0".equals(s)) {
            return Boolean.FALSE;
        }
        throw new IllegalArgumentException("[" + action + "] 字段必须为布尔值: " + key);
    }

    /** 状态字段：接受 "0"/"1" 或数字 0/1，统一转换为字符串。 */
    private static String statusValue(String action, Map<String, Object> a, String key) {
        Object v = a == null ? null : a.get(key);
        if (v == null) {
            return null;
        }
        String s;
        if (v instanceof Number n) {
            s = String.valueOf(n.intValue());
        } else {
            s = String.valueOf(v).trim();
            if (s.isEmpty()) {
                return null;
            }
        }
        if (!("0".equals(s) || "1".equals(s))) {
            throw new IllegalArgumentException("[" + action + "] 字段只能为 0 或 1: " + key);
        }
        return s;
    }

    private static String reqStatus(String action, Map<String, Object> a, String key) {
        String s = statusValue(action, a, key);
        if (s == null) {
            throw missing(action, key);
        }
        return s;
    }

    private static Date optDate(String action, Map<String, Object> a, String key) {
        Object v = a == null ? null : a.get(key);
        if (v == null) {
            return null;
        }
        if (v instanceof Date d) {
            return d;
        }
        if (v instanceof Number n) {
            return new Date(n.longValue());
        }
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            LocalDateTime ldt;
            if (s.length() == 10) {
                ldt = LocalDate.parse(s).atStartOfDay();
            } else {
                ldt = null;
                for (DateTimeFormatter f : List.of(DateTimeFormatter.ISO_LOCAL_DATE_TIME, SPACE_SECONDS, SPACE_MINUTES)) {
                    try {
                        ldt = LocalDateTime.parse(s, f);
                        break;
                    } catch (DateTimeParseException ignore) {
                        // 尝试下一个格式
                    }
                }
                if (ldt == null) {
                    throw new DateTimeParseException("unsupported date", s, 0);
                }
            }
            return Date.from(ldt.atZone(ZoneId.systemDefault()).toInstant());
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("[" + action + "] 字段必须为日期(yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss): " + key);
        }
    }

    private static Long[] optLongArray(String action, Map<String, Object> a, String... keys) {
        for (String key : keys) {
            Object v = a == null ? null : a.get(key);
            if (v == null) {
                continue;
            }
            List<Long> parsed = parseLongList(action, key, v);
            if (!parsed.isEmpty()) {
                return parsed.toArray(new Long[0]);
            }
        }
        return null;
    }

    private static List<Long> parseLongList(String action, String key, Object v) {
        List<Long> out = new ArrayList<>();
        if (v instanceof Collection<?> collection) {
            for (Object item : collection) {
                out.add(toLong(action, key, item));
            }
        } else if (v instanceof Object[] array) {
            for (Object item : array) {
                out.add(toLong(action, key, item));
            }
        } else if (v instanceof Number || v instanceof CharSequence) {
            String s = String.valueOf(v).trim();
            if (s.isEmpty()) {
                return out;
            }
            for (String part : s.split(",")) {
                String p = part.trim();
                if (p.isEmpty()) {
                    continue;
                }
                out.add(toLong(action, key, p));
            }
        } else {
            throw new IllegalArgumentException("[" + action + "] 字段必须为数字列表: " + key);
        }
        for (Long id : out) {
            if (id == null) {
                throw new IllegalArgumentException("[" + action + "] 字段必须为数字列表: " + key);
            }
        }
        return out;
    }

    private static Long[] reqLongArray(String action, Map<String, Object> a, String... keys) {
        Long[] arr = optLongArray(action, a, keys);
        if (arr == null || arr.length == 0) {
            throw missing(action, keys[0]);
        }
        return arr;
    }

    /** 多选删除：支持 ids/postIds/roleIds/userIds 数组或逗号字符串，也支持单 id/具体 id。 */
    private static List<Long> reqIdList(String action, Map<String, Object> a, String pluralKey, String singularKey) {
        Long[] arr = optLongArray(action, a, pluralKey);
        if (arr != null && arr.length > 0) {
            return new ArrayList<>(Arrays.asList(arr));
        }
        Long single = optLong(action, a, singularKey);
        if (single == null) {
            single = optLong(action, a, "id");
        }
        if (single == null) {
            throw missing(action, pluralKey);
        }
        List<Long> out = new ArrayList<>();
        out.add(single);
        return out;
    }

    private static Long[] reqIdArray(String action, Map<String, Object> a, String pluralKey, String singularKey) {
        return reqIdList(action, a, pluralKey, singularKey).toArray(new Long[0]);
    }
}

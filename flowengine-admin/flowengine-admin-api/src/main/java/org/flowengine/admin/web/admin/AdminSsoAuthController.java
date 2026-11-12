package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.util.ObjectUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.domain.service.ISysDeptDomainService;
import org.flowengine.domain.service.ISysMenuDomainService;
import org.flowengine.domain.service.ISysPostDomainService;
import org.flowengine.domain.service.ISysRoleDomainService;
import org.flowengine.domain.service.ISysUserDomainService;
import org.flowengine.domain.service.dto.SysDeptDTO;
import org.flowengine.domain.service.dto.SysPostDTO;
import org.flowengine.domain.service.dto.SysRoleDTO;
import org.flowengine.domain.service.dto.SysUserDTO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.time.Duration;
import java.util.stream.Collectors;

/**
 * SSO统一认证控制器
 * <p>
 * 20260408-依赖倒置改造：不再直接依赖 flowengine-system 的服务接口，
 * 改为依赖 flowengine-domain 中定义的领域服务接口（ISys*DomainService）。
 * 实现细节位于 flowengine-infrastructure 层，委托 flowengine-system 完成实际功能。
 * <p>
 * 核心原则：所有登录入口统一走 {@link LoginHelper#login(LoginUser, SaLoginParameter)}，
 * 确保 Sa-Token Session 中存入完整的 LoginUser，LoginHelper.getLoginUser() 全路径可用。
 *
 * @author 陈伟华
 * @date 2026-04-08
 */
@Slf4j
@Validated
@RestController("feAdminSsoAuthController")
@RequestMapping("/fe/sso/admin/api")
@RequiredArgsConstructor
public class AdminSsoAuthController {

    private final ISysUserDomainService userDomainService;
    private final ISysMenuDomainService menuDomainService;
    private final ISysRoleDomainService roleDomainService;
    private final ISysDeptDomainService deptDomainService;
    private final ISysPostDomainService postDomainService;

    // 安全加固（20261113 审计 P1-04）：账号级爆破防护阈值，与主登录 user.password 口径一致。
    private static final int MAX_RETRY_COUNT = 5;
    private static final int LOCK_TIME_MINUTES = 10;

    /**
     * 记录一次登录失败：递增计数并带 TTL 写入（避免无 TTL 永久锁死账号的 DoS）。
     */
    private void recordLoginFail(String failCntKey, int currentFailCnt) {
        int failCnt = currentFailCnt + 1;
        RedisUtils.setCacheObject(failCntKey, failCnt, Duration.ofMinutes(LOCK_TIME_MINUTES));
        if (failCnt >= MAX_RETRY_COUNT) {
            log.warn("[SSO] 账号已锁定: key={}, failCnt={}", failCntKey, failCnt);
        }
    }

    /**
     * SSO统一登录
     */
    @SaIgnore
    @PostMapping("/login")
    public R<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        long startTime = System.currentTimeMillis();

        String username = body.get("username");
        String password = body.get("password");
        String appId = body.get("appId");

        log.info("[SSO] 登录请求 - 用户: {}, 应用: {}", username, appId);

        // 参数校验
        if (StringUtils.isBlank(username)) {
            return R.fail("用户名不能为空");
        }
        if (StringUtils.isBlank(password)) {
            return R.fail("密码不能为空");
        }

        // 安全加固（20261113 审计 P1-04）：锁定前置检查 + 账号级失败计数。
        // 此前该入口无任何爆破防护（无计数/无验证码/无限流），可无限尝试密码。
        String failCntKey = "sso_admin_login_fail_cnt:" + username;
        int currentFailCnt = ObjectUtil.defaultIfNull(RedisUtils.getCacheObject(failCntKey), 0);
        if (currentFailCnt >= MAX_RETRY_COUNT) {
            log.warn("[SSO] 账号锁定中，拒绝登录: username={}, failCnt={}", username, currentFailCnt);
            return R.fail("用户名或密码错误");
        }

        // 查询用户（领域服务）
        Optional<SysUserDTO> userOpt = userDomainService.findByUserName(username);
        if (userOpt.isEmpty()) {
            log.warn("[SSO] 登录失败 - 用户不存在: {}", username);
            recordLoginFail(failCntKey, currentFailCnt);
            return R.fail("用户名或密码错误");
        }
        SysUserDTO user = userOpt.get();

        // 验证密码（使用 BCrypt，与 RuoYi 系统完全一致）
        if (!cn.hutool.crypto.digest.BCrypt.checkpw(password, user.getPassword())) {
            log.warn("[SSO] 登录失败 - 密码错误: {}", username);
            recordLoginFail(failCntKey, currentFailCnt);
            return R.fail("用户名或密码错误");
        }
        // 登录成功，清失败计数
        RedisUtils.deleteObject(failCntKey);

        // 检查用户状态
        if (SystemConstants.DISABLE.equals(user.getStatus())) {
            log.warn("[SSO] 登录失败 - 用户已停用: {}", username);
            return R.fail("用户已停用");
        }

        // 构建完整的 LoginUser（参照 SysLoginService.buildLoginUser）
        LoginUser loginUser = buildLoginUser(user);

        // 构建 Sa-Token 登录参数（参照 PasswordAuthStrategy）
        SaLoginParameter model = new SaLoginParameter();
        model.setExtra(LoginHelper.TENANT_KEY, user.getTenantId());
        model.setExtra(LoginHelper.USER_KEY, user.getUserId());
        model.setExtra(LoginHelper.USER_NAME_KEY, user.getUserName());
        model.setExtra(LoginHelper.DEPT_ID_KEY, user.getDeptId());
        model.setExtra(LoginHelper.DEPT_NAME_KEY, user.getDeptName());
        // 20260408-新增：SSO应用设置 clientId extra，与 SecurityConfig clientId 校验一致
        model.setExtra(LoginHelper.CLIENT_KEY, StringUtils.isNotBlank(appId) ? appId : "sso-app");

        // 注册 Sa-Token 会话（统一入口，确保 LoginHelper.getLoginUser() 全路径可用）
        LoginHelper.login(loginUser, model);

        // 构建返回数据
        Map<String, Object> result = new HashMap<>();
        result.put("token", StpUtil.getTokenValue());
        result.put("userId", user.getUserId());
        result.put("username", user.getUserName());
        result.put("nickName", user.getNickName());
        result.put("deptId", user.getDeptId());
        result.put("deptName", user.getDeptName());
        result.put("appId", appId);
        result.put("expire", StpUtil.getTokenTimeout());

        long duration = System.currentTimeMillis() - startTime;
        log.info("[SSO] 登录成功 - 用户: {}, 耗时: {}ms", username, duration);

        return R.ok(result);
    }

    /**
     * SSO Token验证
     */
    @SaIgnore
    @GetMapping("/verify")
    public R<Map<String, Object>> verify(@RequestParam String token) {
        try {
            // 使用 getSession 检查 token 是否有效
            cn.dev33.satoken.session.SaSession session = StpUtil.getTokenSessionByToken(token);
            if (session == null) {
                return R.fail("Token无效或已过期");
            }

            long userId = StpUtil.getLoginIdAsLong();
            Optional<SysUserDTO> userOpt = userDomainService.findById(userId);
            if (userOpt.isEmpty()) {
                return R.fail("用户不存在");
            }
            SysUserDTO user = userOpt.get();

            Map<String, Object> result = new HashMap<>();
            result.put("userId", user.getUserId());
            result.put("username", user.getUserName());
            result.put("nickName", user.getNickName());
            result.put("deptId", user.getDeptId());
            result.put("deptName", user.getDeptName());

            return R.ok(result);
        } catch (Exception e) {
            log.error("[SSO] Token验证失败: {}", e.getMessage());
            return R.fail("Token验证失败");
        }
    }

    /**
     * SSO统一登出
     * <p>
     * 20260417-修复：使用 disable + logout 代替不存在的 logoutByTokenValue 方法
     */
    @SaIgnore
    @PostMapping("/logout")
    public R<Void> logout(@RequestParam(required = false) String token) {
        try {
            // 仅允许禁用当前登录会话自身的 token，禁止匿名或他人通过传入 token 禁用其他会话
            if (StringUtils.isNotBlank(token) && StpUtil.isLogin()) {
                String currentToken = StpUtil.getTokenValue();
                if (token.equals(currentToken)) {
                    StpUtil.disable(token, -1); // 禁用当前 token
                }
            }
            StpUtil.logout();
            log.info("[SSO] 登出成功");
            return R.ok();
        } catch (Exception e) {
            log.error("[SSO] 登出失败: {}", e.getMessage());
            return R.fail("登出失败");
        }
    }

    /**
     * 获取当前登录用户信息
     * <p>
     * 20260408-修复：直接使用 LoginHelper.getLoginUser() 获取已缓存的完整用户数据，
     * 避免每次都查询数据库，且与系统其他模块行为一致。
     */
    @GetMapping("/user/info")
    public R<Map<String, Object>> getUserInfo() {
        try {
            LoginUser loginUser = LoginHelper.getLoginUser();
            if (ObjectUtil.isNull(loginUser)) {
                return R.fail("用户未登录");
            }

            Map<String, Object> result = new HashMap<>();
            result.put("userId", loginUser.getUserId());
            result.put("username", loginUser.getUsername());
            result.put("nickName", loginUser.getNickname());
            result.put("deptId", loginUser.getDeptId());
            result.put("deptName", loginUser.getDeptName());
            result.put("tenantId", loginUser.getTenantId());
            result.put("userType", loginUser.getUserType());
            result.put("clientKey", loginUser.getClientKey());

            return R.ok(result);
        } catch (Exception e) {
            log.error("[SSO] 获取用户信息失败: {}", e.getMessage());
            return R.fail("获取用户信息失败");
        }
    }

    /**
     * 获取当前登录用户扩展信息
     * <p>
     * 20260408-修复：修正逻辑表达式（原来永远返回 null）和空指针问题。
     */
    @GetMapping("/user/extension")
    public R<Map<String, Object>> getUserExtension() {
        try {
            LoginUser loginUser = LoginHelper.getLoginUser();
            if (ObjectUtil.isNull(loginUser)) {
                return R.fail("用户未登录");
            }

            Map<String, Object> result = new HashMap<>();
            result.put("userId", loginUser.getUserId());
            result.put("username", loginUser.getUsername());
            result.put("nickName", loginUser.getNickname());
            // 扩展字段可按需补充
            return R.ok(result);
        } catch (Exception e) {
            log.error("[SSO] 获取用户扩展信息失败: {}", e.getMessage());
            return R.fail("获取用户扩展信息失败");
        }
    }

    /**
     * 刷新Token
     * <p>
     * 20260408-修复：刷新 Token 时保持完整的 LoginUser，而非仅用 userId 重新登录，
     * 确保刷新前后 Sa-Token Session 数据一致。
     */
    @SaIgnore
    @PostMapping("/refresh")
    public R<Map<String, Object>> refresh(@RequestParam String token) {
        try {
            // 检查 token 是否有效
            cn.dev33.satoken.session.SaSession session = StpUtil.getTokenSessionByToken(token);
            if (session == null) {
                return R.fail("Token无效或已过期");
            }

            // 获取当前登录用户的完整数据
            LoginUser loginUser = LoginHelper.getLoginUser();
            if (ObjectUtil.isNull(loginUser)) {
                // 兜底：从数据库重建
                long userId = StpUtil.getLoginIdAsLong();
                Optional<SysUserDTO> userOpt = userDomainService.findById(userId);
                if (userOpt.isEmpty()) {
                    return R.fail("用户不存在");
                }
                loginUser = buildLoginUser(userOpt.get());
            }

            // 注销旧 Token
            StpUtil.logout();

            // 重新登录（保持与 login 方法一致的参数）
            SaLoginParameter model = new SaLoginParameter();
            model.setExtra(LoginHelper.TENANT_KEY, loginUser.getTenantId());
            model.setExtra(LoginHelper.USER_KEY, loginUser.getUserId());
            model.setExtra(LoginHelper.USER_NAME_KEY, loginUser.getUsername());
            model.setExtra(LoginHelper.DEPT_ID_KEY, loginUser.getDeptId());
            model.setExtra(LoginHelper.DEPT_NAME_KEY, loginUser.getDeptName());
            model.setExtra(LoginHelper.CLIENT_KEY, "sso-app");
            // 刷新 Token 属于续期，不按新登录记审计日志
            LoginHelper.renew(loginUser, model);

            Map<String, Object> result = new HashMap<>();
            result.put("token", StpUtil.getTokenValue());
            result.put("expire", StpUtil.getTokenTimeout());

            log.info("[SSO] Token刷新成功");
            return R.ok(result);
        } catch (Exception e) {
            log.error("[SSO] Token刷新失败: {}", e.getMessage());
            return R.fail("Token刷新失败");
        }
    }

    /**
     * 构建登录用户对象
     * <p>
     * 参照 {@link org.flowengine.web.service.SysLoginService#buildLoginUser} 实现，
     * 确保 SSO 登录与标准登录（AuthController/PasswordAuthStrategy）产生相同的 LoginUser 结构。
     *
     * @param user 领域用户DTO
     * @return 完整的 LoginUser
     */
    private LoginUser buildLoginUser(SysUserDTO user) {
        LoginUser loginUser = new LoginUser();
        Long userId = user.getUserId();
        loginUser.setTenantId(user.getTenantId());
        loginUser.setUserId(userId);
        loginUser.setDeptId(user.getDeptId());
        loginUser.setUsername(user.getUserName());
        loginUser.setNickname(user.getNickName());
        loginUser.setUserType(user.getUserType());
        // 菜单权限（@SaCheckPermission 依赖此数据，由领域服务提供）
        loginUser.setMenuPermission(menuDomainService.selectMenuPermsByUserId(userId));
        // 角色权限（@SaCheckRole 依赖此数据，由领域服务提供）
        loginUser.setRolePermission(roleDomainService.selectRolePermissionByUserId(userId));
        // 部门名称（AuditD 注解等审计字段依赖此数据）
        if (ObjectUtil.isNotNull(user.getDeptId())) {
            Optional<SysDeptDTO> deptOpt = deptDomainService.findById(user.getDeptId());
            loginUser.setDeptName(deptOpt.map(SysDeptDTO::getDeptName).orElse(StringUtils.EMPTY));
            loginUser.setDeptCategory(deptOpt.map(SysDeptDTO::getDeptCategory).orElse(StringUtils.EMPTY));
        }
        // 角色和岗位信息
        List<SysRoleDTO> roles = roleDomainService.findRolesByUserId(userId);
        List<SysPostDTO> posts = postDomainService.findPostsByUserId(userId);
        loginUser.setRoles(roles.stream().map(r -> {
            org.flowengine.common.core.domain.dto.RoleDTO dto = new org.flowengine.common.core.domain.dto.RoleDTO();
            dto.setRoleId(r.getRoleId());
            dto.setRoleName(r.getRoleName());
            dto.setRoleKey(r.getRoleKey());
            return dto;
        }).toList());

        loginUser.setPosts(posts.stream().map(p -> {
            org.flowengine.common.core.domain.dto.PostDTO dto = new org.flowengine.common.core.domain.dto.PostDTO();
            dto.setPostId(p.getPostId());
            dto.setPostName(p.getPostName());
            dto.setPostCode(p.getPostCode());
            return dto;
        }).toList());
        return loginUser;
    }
}
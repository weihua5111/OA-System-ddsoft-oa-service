package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.enums.LoginType;
import org.flowengine.common.core.exception.user.UserException;
import org.flowengine.common.core.utils.StringUtils;
import cn.hutool.core.util.ObjectUtil;
import org.flowengine.common.ratelimiter.annotation.RateLimiter;
import org.flowengine.common.ratelimiter.enums.LimitType;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.common.core.domain.dto.PostDTO;
import org.flowengine.common.core.domain.dto.RoleDTO;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.domain.SysClient;
import org.flowengine.system.domain.SysUser;
import org.flowengine.system.domain.vo.SysClientVo;
import org.flowengine.system.domain.vo.SysPostVo;
import org.flowengine.system.domain.vo.SysRoleVo;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.mapper.SysClientMapper;
import org.flowengine.system.mapper.SysUserMapper;
import org.flowengine.system.service.ISysPermissionService;
import org.flowengine.system.service.ISysPostService;
import org.flowengine.system.service.ISysRoleService;
import org.flowengine.web.service.SysLoginService;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260326-陈伟华-设计器兼容登录控制器
 * 目标：让 design 前端（LoginDialog）能够登录 RuoYi-Vue-Plus-5.X 后端
 *
 * 差异点（srjeeping vs RuoYi-Vue-Plus-5.X）：
 * 1. 路径：前端发 POST /api/login
 * 2. 成功码：前端期望 R.ok() -> {code:200}，RuoYi 默认就是 200
 * 3. Token 字段：前端期望 data.access_token，LoginVo 已有 @JsonProperty("access_token")
 * 4. clientId 校验：RuoYi 必须查 sys_client 表，前端未传 -> 改为可选/默认取
 *
 * 20261019-chenweihua-第 1 条原写作「参数为 Query Params（与 design 的 axios params 一致）」，
 * 这句话会让后来的维护者以为凭据必须走查询串。实际不是：@RequestParam 取的是
 * request.getParameter()，而 application/x-www-form-urlencoded 的请求体会被 Servlet 容器
 * 并入参数表，因此查询串与表单体两种传法都绑定得到。桌面端 oa-electron 已改为把凭据放表单体，
 * 让明文口令不再进 URL——查询串会被原样记录进访问日志、反向代理日志与抓包历史。
 * 本接口的绑定方式因此无需改动，两种传法都仍然可用。
 *
 * 另注：本类只提供 POST /api/login。SSO 的同名端点在 SsoAuthController 上，类级
 * @RequestMapping("/sso") 使其实际路径为 POST /sso/api/login，两者不冲突。
 *
 * 注意：本接口用于 design 前端，/auth/login 保持不变（供其他前端使用）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/api")
// 20261018-chenweihua-安全整改（L-6）：类级 @SaIgnore 已删除，改为方法级。
// 登录接口必须匿名，写在类上会让将来挂到 /api 下的新端点默认匿名且无提示。
public class DesignLoginController {

    private final SysUserMapper userMapper;
    private final SysClientMapper clientMapper;
    private final ISysRoleService roleService;
    private final ISysPostService postService;
    private final ISysPermissionService permissionService;
    private final SysLoginService loginService;

    /**
     * 20260326-陈伟华-设计器兼容登录接口
     * 前端调用：POST /api/login
     * 前端参数：username, password, tenantId, clientId, grantType, code, uuid
     *
     * 20261019-chenweihua-参数来源不限查询串或表单体（依据见类注释）。请不要再要求前端把
     * password 放回查询串：URL 会被原样记录进访问日志与反向代理日志，而密码的排查价值
     * 不值得这个代价。本方法上方的 log.info 只输出 username / tenantId / clientId，
     * 不含 password，保持现状。
     *
     * 返回格式（兼容 design 前端 LoginDialog 期望）：
     * {
     *   "code": 200,
     *   "data": {
     *     "access_token": "sa:xxx",
     *     "expire_in": 12345,
     *     "loginName": "admin",
     *     "name": "管理员"
     *   },
     *   "msg": "登录成功"
     * }
     */
    @RateLimiter(time = 60, count = 20, limitType = LimitType.IP)
    @SaIgnore
    @PostMapping("/login")
    public R<Map<String, Object>> login(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String password,
            @RequestParam(required = false, defaultValue = "000000") String tenantId,
            @RequestParam(required = false) String clientId,
            @RequestParam(required = false, defaultValue = "password") String grantType,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String uuid) {

        log.info("[DesignLogin /api/login] 收到登录请求: username={}, tenantId={}, clientId={}",
            username, tenantId, clientId);

        // 20260326-陈伟华-校验必填字段
        if (StringUtils.isBlank(username)) {
            return R.fail("用户名不能为空");
        }
        if (StringUtils.isBlank(password)) {
            return R.fail("密码不能为空");
        }

        // 20260326-陈伟华-clientId 未传时：查 sys_client 取第一个启用的（绕过强制校验）
        String actualClientId = clientId;
        if (StringUtils.isBlank(actualClientId)) {
            SysClientVo defaultClient = clientMapper.selectVoOne(
                new LambdaQueryWrapper<SysClient>()
                    .eq(SysClient::getStatus, SystemConstants.NORMAL)
                    .orderByAsc(SysClient::getId)
                    .last("LIMIT 1"));
            if (defaultClient != null) {
                actualClientId = defaultClient.getClientId();
                log.info("[DesignLogin /api/login] 未传 clientId，使用默认: {}", actualClientId);
            } else {
                log.warn("[DesignLogin /api/login] 未传 clientId，且无默认客户端");
                actualClientId = "admin-app";
            }
        }

        // 20260508-陈伟华-构建 LoginUser 并登录（使用 LoginHelper.login 确保 getInfo 能正确读取）
        org.flowengine.common.core.domain.model.LoginUser loginUser;
        try {
            loginUser = TenantHelper.dynamic(tenantId, () -> {
                SysUserVo dromaraUser = userMapper.selectVoOne(
                    new LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getUserName, username));
                log.info("[DesignLogin /api/login] 查询到用户: {}", dromaraUser != null ? dromaraUser.getUserName() : "null");

                // 20261018-安全加固（SEC-01-01，账户枚举）：设计器登录原把
                // 「用户不存在」（并回显账号）与「已停用」分两种文案抛出，与密码错误响应形成枚举通道，
                // 统一为 user.password.not.match。下方 checkLogin 的失败计数与锁定机制不受影响。
                if (ObjectUtil.isNull(dromaraUser)) {
                    throw new UserException("user.password.not.match", username);
                }
                if (SystemConstants.DISABLE.equals(dromaraUser.getStatus())) {
                    throw new UserException("user.password.not.match", username);
                }

                // 20260326-陈伟华-RuoYi 用 BCrypt，前端传明文密码，直接比对
                // R2-E 修复：复用 SysLoginService.checkLogin 的 Redis 失败计数 + 锁定机制，替代裸 BCrypt 比对
                loginService.checkLogin(LoginType.PASSWORD, tenantId, username,
                    () -> !BCrypt.checkpw(password, dromaraUser.getPassword()));
                log.info("[DesignLogin /api/login] 密码校验通过，构建 ruoyi 版 LoginUser...");

                // 20260508-陈伟华-构建完整 LoginUser（包含权限，供 LoginHelper.getLoginUser() 使用）
                org.flowengine.common.core.domain.model.LoginUser result = new org.flowengine.common.core.domain.model.LoginUser();
                result.setTenantId(dromaraUser.getTenantId());
                result.setUserId(dromaraUser.getUserId());
                result.setDeptId(dromaraUser.getDeptId());
                result.setUsername(dromaraUser.getUserName());
                result.setNickname(dromaraUser.getNickName());
                result.setUserType(dromaraUser.getUserType());
                result.setDeptName(dromaraUser.getDeptName());

                // 20260508-陈伟华-设置权限信息（必须在 TenantHelper.dynamic 内查询，否则数据权限失效）
                Long userId = dromaraUser.getUserId();
                result.setMenuPermission(permissionService.getMenuPermission(userId));
                result.setRolePermission(permissionService.getRolePermission(userId));

                // 设置角色和岗位信息
                List<SysRoleVo> roles = roleService.selectRolesByUserId(userId);
                List<SysPostVo> posts = postService.selectPostsByUserId(userId);
                result.setRoles(new java.util.ArrayList<>(roles.stream().map(r -> {
                    RoleDTO dto = new RoleDTO();
                    dto.setRoleId(r.getRoleId());
                    dto.setRoleName(r.getRoleName());
                    dto.setRoleKey(r.getRoleKey());
                    dto.setDataScope(r.getDataScope());
                    return dto;
                }).toList()));
                result.setPosts(new java.util.ArrayList<>(posts.stream().map(p -> {
                    PostDTO dto = new PostDTO();
                    dto.setPostId(p.getPostId());
                    dto.setPostName(p.getPostName());
                    dto.setPostCode(p.getPostCode());
                    return dto;
                }).toList()));

                log.info("[DesignLogin /api/login] ruoyi 版 LoginUser 构建完成, userId={}", result.getUserId());
                return result;
            });
        } catch (UserException e) {
            log.warn("[DesignLogin /api/login] 登录失败: {} - {}", username, e.getMessage());
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[DesignLogin /api/login] 构建 LoginUser 异常", e);
            return R.fail("登录失败: " + e.getMessage());
        }

        // 20260508-陈伟华-使用 LoginHelper.login() 统一处理（自动写 Redis，确保 getLoginUser() 能读到）
        try {
            LoginHelper.login(loginUser, new cn.dev33.satoken.stp.parameter.SaLoginParameter()
                .setTimeout(12 * 60 * 60L)
                .setActiveTimeout(-1));
            log.info("[DesignLogin /api/login] LoginHelper.login() 完成, userId={}", loginUser.getUserId());
        } catch (Exception e) {
            log.error("[DesignLogin /api/login] LoginHelper.login() 异常: ", e);
            return R.fail("登录失败: " + e.getMessage());
        }

        String newToken = StpUtil.getTokenValue();
        // R2-E 修复：日志不再打印 token 前缀，避免令牌片段写入日志
        log.info("[DesignLogin /api/login] 登录成功: {}", username);

        // 20260326-陈伟华-构建前端期望的返回值
        Map<String, Object> data = new HashMap<>();
        data.put("access_token", newToken);
        data.put("expire_in", 12 * 60 * 60);
        data.put("loginName", loginUser.getUsername());
        data.put("name", loginUser.getNickname());

        return R.ok("登录成功", data);
    }
}

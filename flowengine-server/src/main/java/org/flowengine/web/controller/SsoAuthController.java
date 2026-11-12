package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.constant.TenantConstants;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.domain.model.PasswordLoginBody;
import org.flowengine.common.core.exception.user.UserException;
import org.flowengine.common.core.utils.MessageUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.common.web.config.properties.CaptchaProperties;
import org.flowengine.system.domain.SysUser;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.mapper.SysUserMapper;
import org.flowengine.system.service.ISysMenuService;
import org.flowengine.system.service.ISysPermissionService;
import org.flowengine.web.service.SysLoginService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * 20260324-陈伟华-SSO 统一认证控制器
 * 功能：提供跨系统的统一登录、验证、登出接口
 * 说明：为所有前端项目提供 SSO 认证服务，兼容 Sa-Token
 * 20260325+陈伟华-参照 PasswordAuthStrategy + AuthController 修正所有 API
 */
@Tag(description = "SsoAuthController", name = "SSO统一认证管理")
@Slf4j
@RequiredArgsConstructor
@RestController("ssoAuthControllerV2")
@RequestMapping("/sso")
// 20261018-chenweihua-安全整改（M-4 / L-6）：类级 @SaIgnore 已删除，改为逐方法标注。
// 本类 4 个端点全部以「SSO 票据」为凭据、由持有票据的调用方发起，业务上必须匿名；
// 但把放行写在类上会让新增端点默认匿名且毫无提示。逐方法标注后，
// 新增端点在没写 @SaIgnore 时会直接被全局 SaInterceptor 拦下。
public class SsoAuthController {

    /**
     * 20260324-陈伟华-Redis Key 前缀，用于存储 SSO Token
     */
    private static final String SSO_TOKEN_PREFIX = "sso:token:";

    /**
     * 20260324-陈伟华-Token 有效期（秒），默认 2 小时
     */
    private static final long SSO_TOKEN_EXPIRE = 2 * 60 * 60L;

    private final SysLoginService loginService;
    private final SysUserMapper userMapper;
    private final ISysPermissionService permissionService;
    private final ISysMenuService menuService;
    private final CaptchaProperties captchaProperties;

    @Value("${user.password.maxRetryCount:5}")
    private Integer maxRetryCount;

    /**
     * 20261019-安全加固（SEC-01-03）：锁定时长，与 {@code SysLoginService} 读同一个配置键，
     * 保证 SSO 与主登录两套失败计数口径一致。
     */
    @Value("${user.password.lockTime:10}")
    private Integer lockTime;

    /**
     * 20260324-陈伟华-SSO 统一登录接口
     * 接收用户名密码，返回 SSO Token
     */
    @Operation(summary = "SSO统一登录", description = "接收用户名密码，返回SSO Token")
    @SaIgnore
    @PostMapping("/api/login")
    public R<Map<String, Object>> login(@RequestBody String body) {
        // 20261016-chenweihua：原实现把登录原始请求体打进 INFO 日志，body 含 password 明文，
        // 等于每笔登录都把用户口令落盘；排障只需 username / tenantId（下一行已输出）。
        log.info("[SSO /api/login] 收到登录请求");

        // 20260325+陈伟华-修正：参照 PasswordAuthStrategy + AuthController
        // 解析登录体
        PasswordLoginBody loginBody = JsonUtils.parseObject(body, PasswordLoginBody.class);
        log.info("[SSO /api/login] 解析后 - username: {}, tenantId: {}", loginBody.getUsername(), loginBody.getTenantId());

        // 20260325+陈伟华-修正：跳过 ValidatorUtils.validate()（会触发父类 LoginBody 的 @NotBlank 校验，
        // clientId/grantType 对 SSO 无意义），改为手动校验 SSO 必填字段
        if (StringUtils.isBlank(loginBody.getUsername())) {
            log.warn("[SSO /api/login] 用户名为空");
            throw new UserException("user.not.exists", "");
        }
        if (StringUtils.isBlank(loginBody.getPassword())) {
            log.warn("[SSO /api/login] 密码为空");
            throw new UserException("user.password.not.match", 0);
        }

        String tenantId = loginBody.getTenantId();
        String username = loginBody.getUsername();
        String password = loginBody.getPassword();

        // 20260325+陈伟华-修正：默认租户不校验（非默认租户才校验）
        if (!TenantConstants.DEFAULT_TENANT_ID.equals(tenantId)) {
            loginService.checkTenant(tenantId);
        }

        // 20260325+陈伟华-在指定租户下查询用户并校验密码
        LoginUser loginUser = TenantHelper.dynamic(tenantId, () -> {
            org.flowengine.system.domain.vo.SysUserVo user = userMapper.selectVoOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUserName, username));

            // 20261018-安全加固（SEC-01-01，账户枚举）：
            // ① 「用户不存在」（回显账号）与「已停用」合并为统一文案；
            // ② retry.limit.exceed 也必须合并——它只在密码校验分支内抛出，
            //    而该分支要求用户已存在，若保留独立文案，攻击者连发 5 次错密即可
            //    用「是否提示已锁定」反查账号是否存在，等于绕过前一项修复。
            // server 侧日志仍记录真实原因与失败次数，可观测性不受影响。
            if (ObjectUtil.isNull(user)) {
                log.info("SSO登录用户：{} 不存在.", username);
                throw new UserException("user.password.not.match", username);
            }
            if (SystemConstants.DISABLE.equals(user.getStatus())) {
                log.info("SSO登录用户：{} 已被停用.", username);
                throw new UserException("user.password.not.match", username);
            }

            // 安全加固（20261113 审计 P1-03）：锁定前置检查——与主登录 SysLoginService.checkLogin 同口径。
            // 此前只在密码错误分支递增计数，锁定期间正确密码仍能登录、无前置拦截。现先查计数，达阈值直接拒绝。
            String failCntKey = "login_fail_cnt:" + username;
            int currentFailCnt = ObjectUtil.defaultIfNull(RedisUtils.getCacheObject(failCntKey), 0);
            if (currentFailCnt >= maxRetryCount) {
                log.warn("[SSO /api/login] 账号锁定中，拒绝登录: username={}, failCnt={}", username, currentFailCnt);
                throw new UserException("user.password.not.match", currentFailCnt);
            }

            // 20260325+陈伟华-密码校验
            if (BCrypt.checkpw(password, user.getPassword())) {
                // 登录成功，清错误次数
                RedisUtils.deleteObject(failCntKey);
            } else {
                // 登录失败，记录错误次数（带 TTL，与 SysLoginService 账号级失败计数口径一致，
                // 避免无 TTL 导致账号被永久锁死的 DoS）。
                int failCnt = currentFailCnt + 1;
                RedisUtils.setCacheObject(failCntKey, failCnt, Duration.ofMinutes(lockTime));
                if (failCnt >= maxRetryCount) {
                    log.warn("[SSO /api/login] 账号已锁定: username={}, failCnt={}", username, failCnt);
                }
                throw new UserException("user.password.not.match", failCnt);
            }

            // 20260325+陈伟华-构建登录用户（包含权限信息）
            return loginService.buildLoginUser(user);
        });

        // 20260325+陈伟华-注册 Sa-Token 会话（SSO 专用过期时间，非 getTokenTimeout 剩余时间）
        SaLoginParameter model = new SaLoginParameter();
        model.setTimeout(SSO_TOKEN_EXPIRE);
        // 20261002-chenweihua：补 userId/username/dept extra（须在 StpUtil.login 前设置），
        // 与 LoginHelper.login() 口径一致，保证会话重建可定位用户并回源权限
        model.setExtra(LoginHelper.USER_KEY, loginUser.getUserId());
        model.setExtra(LoginHelper.USER_NAME_KEY, loginUser.getUsername());
        model.setExtra(LoginHelper.DEPT_KEY, loginUser.getDeptId());
        model.setExtra(LoginHelper.DEPT_NAME_KEY, loginUser.getDeptName());
        model.setExtra(LoginHelper.TENANT_KEY, loginUser.getTenantId());
        StpUtil.login(loginUser.getLoginId(), model);
        String satoken = StpUtil.getTokenValue();
        // 20261002-chenweihua：会话写入统一走 LoginHelper.cacheLoginUser，TTL 对齐 token，消除永不过期的僵尸会话键
        LoginHelper.cacheLoginUser(loginUser);
        // 20260329-安全优化：删除 Token 日志，避免敏感信息泄露
        log.info("[SSO /api/login] Sa-Token 生成成功");

        // 20260325+陈伟华-生成 SSO 通用 Token 并写入 Redis
        String ssoToken = generateSsoToken(loginUser.getUserId(), loginUser.getUsername());
        String redisKey = SSO_TOKEN_PREFIX + ssoToken;
        Map<String, Object> tokenData = new HashMap<>();
        tokenData.put("userId", loginUser.getUserId());
        tokenData.put("username", loginUser.getUsername());
        tokenData.put("tenantId", loginUser.getTenantId());
        tokenData.put("saToken", satoken);
        RedisUtils.setCacheObject(redisKey, tokenData, Duration.ofSeconds(SSO_TOKEN_EXPIRE));

        // 20260329-安全优化：删除 Token 日志，避免敏感信息泄露
        log.info("[SSO] 登录成功 - 用户: {}", loginUser.getUsername());

        // 20260324-陈伟华-构建返回结果
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("token", ssoToken);      // Redis 票据（Base64）
        result.put("saToken", satoken);      // Sa-Token（JWT）
        result.put("expire", SSO_TOKEN_EXPIRE * 1000);
        result.put("user", buildUserInfo(loginUser));

        log.info("[SSO /api/login] 返回结果 keys: {}", result.keySet());
        return R.ok(result);
    }

    /**
     * 20260324-陈伟华-验证 SSO Token 接口
     */
    @Operation(summary = "验证SSO Token", description = "验证Token有效性，返回用户信息")
    @SaIgnore
    @PostMapping("/api/verify")
    public R<Map<String, Object>> verify(
            @Parameter(description = "Token") @RequestParam String token,
            @Parameter(description = "应用ID") @RequestParam(required = false) String appId) {

        // 20260329-安全优化：仅记录日志，不打印 token 内容
        log.debug("[SSO] 验证 Token");

        if (StringUtils.isBlank(token)) {
            return R.fail("Token不能为空");
        }

        try {
            String redisKey = SSO_TOKEN_PREFIX + token;
            Object tokenData = RedisUtils.getCacheObject(redisKey);

            if (tokenData == null) {
                log.warn("[SSO] Token 验证失败 - 无效或已过期");
                return R.fail("Token无效或已过期");
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) tokenData;
            Long userId = Long.valueOf(data.get("userId").toString());
            String username = (String) data.get("username");
            String tenantId = (String) data.get("tenantId");

            // 20260325+陈伟华-修正：SysUserVo 无 getPermissions()，通过 permissionService 获取
            SysUserVo user = TenantHelper.dynamic(tenantId,
                () -> userMapper.selectVoOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUserId, userId)));

            if (user == null) {
                return R.fail("用户不存在");
            }

            // 20260325+陈伟华-刷新 Redis TTL
            RedisUtils.expire(redisKey, SSO_TOKEN_EXPIRE);

            log.debug("[SSO] Token 验证成功 - 用户: {}", username);

            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("user", buildUserInfo(user));

            return R.ok(result);

        } catch (Exception e) {
            log.error("[SSO] Token 验证异常", e);
            return R.fail("验证失败: " + e.getMessage());
        }
    }

    // 20261016-chenweihua-安全加固：已删除原 POST /api/token/unfreeze 端点。
    // 原因：该类上有类级 @SaIgnore，该端点因此完全匿名可达，而形参 secret 声明后从未被
    // 任何代码校验——任何人都能把任意 token 从 Sa-Token 冻结列表（global:satoken:
    // token_frozen_list）中移除，等于「复活已被吊销/冻结的会话」，且调用方与 token
    // 属主之间无任何绑定。全仓（含 oa-web 前端）无任何调用方，故直接移除整个端点。
    // 若运维确需解冻：直接连 Redis 执行 SREM global:satoken:token_frozen_list <token>，
    // 该操作本身已要求 Redis 特权访问，比开放一个匿名 HTTP 端点更安全。

    /**
     * 20260326-陈伟华-SSO 统一登出接口
     */
    @Operation(summary = "SSO统一登出", description = "清除Token，销毁会话")
    @SaIgnore
    @PostMapping("/api/logout")
    public R<Void> logout(
            @Parameter(description = "Token") @RequestParam String token,
            @Parameter(description = "应用ID") @RequestParam(required = false) String appId) {

        // 20261017-chenweihua-安全加固（N-61，审计报告 P2）：原为
        //   log.info("[SSO] 登出请求 - Token: {}, App: {}", StringUtils.substring(token, 0, 20), appId);
        // 令牌前 20 字符进 INFO 日志：JWT/票据前缀高度可识别，日志系统、采集链路、
        // 备份盘上的日志文件等于一份「可关联到具体令牌」的索引，配合同机其它日志即可串联。
        // 这里只保留 appId 作为关联维度，不再输出任何令牌片段（含掩码片段）。
        log.info("[SSO] 登出请求 - App: {}, 令牌长度: {}", appId, token == null ? 0 : token.length());

        // 20261018-chenweihua-安全整改（M-2）：本类带类级 @SaIgnore，端点完全匿名可达。
        // 原实现 token 形参与调用方无任何绑定，且 Redis 查不到票据时走 else 分支直接
        // logoutByTokenValue(token)，等于允许匿名者吊销任意 Sa-Token 会话——令牌可从
        // 网关访问日志、Referer、前端控制台泄露，命中即强制目标用户下线。
        // 同项目 AdminSsoAuthController 的同语义端点已按「仅当前会话自身」收口，此处对齐。
        if (!StpUtil.isLogin()) {
            return R.fail("未登录，无法代为登出");
        }
        String currentToken = StpUtil.getTokenValue();

        try {
            String redisKey = SSO_TOKEN_PREFIX + token;

            // 20260325+陈伟华-先取 saToken 再删 Redis
            Object tokenData = RedisUtils.getCacheObject(redisKey);
            if (tokenData != null) {
                @SuppressWarnings("unchecked")
                Map<String, Object> data = (Map<String, Object>) tokenData;
                // 票据属主必须就是当前调用者，否则拒绝代登出
                Object ticketOwner = data.get("userId");
                if (ticketOwner == null || !String.valueOf(ticketOwner).equals(String.valueOf(LoginHelper.getUserId()))) {
                    log.warn("[SSO] 登出被拒：票据属主与调用者不一致");
                    return R.fail("无权登出该会话");
                }
                String saToken = (String) data.get("saToken");
                if (StringUtils.isNotBlank(saToken)) {
                    try {
                        StpUtil.logoutByTokenValue(saToken);
                    } catch (Exception e) {
                        log.debug("[SSO] Sa-Token 登出失败，可能已过期", e);
                    }
                }
            } else {
                // 非票据路径只认「当前会话自身」，不再按传入值吊销任意会话
                if (!token.equals(currentToken)) {
                    log.warn("[SSO] 登出被拒：传入令牌非当前会话");
                    return R.fail("Token无效或无权登出");
                }
                try {
                    StpUtil.logoutByTokenValue(token);
                } catch (Exception e) {
                    log.debug("[SSO] 按 saToken 登出失败，可能已过期或非会话令牌", e);
                }
            }

            RedisUtils.deleteObject(redisKey);
            log.info("[SSO] 登出成功");
            return R.ok();

        } catch (Exception e) {
            log.error("[SSO] 登出异常", e);
            return R.ok(); // 登出接口总是返回成功
        }
    }

    /**
     * 20260324-陈伟华-获取当前登录用户信息
     */
    @Operation(summary = "获取当前用户信息", description = "通过Token获取用户信息")
    @SaIgnore
    @GetMapping("/api/user/info")
    public R<Map<String, Object>> getUserInfo(
            @Parameter(description = "Token") @RequestParam String token) {

        try {
            if (StringUtils.isBlank(token)) {
                return R.fail("Token不能为空");
            }

            String redisKey = SSO_TOKEN_PREFIX + token;
            Object tokenData = RedisUtils.getCacheObject(redisKey);

            if (tokenData == null) {
                return R.fail("Token无效或已过期");
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) tokenData;
            Long userId = Long.valueOf(data.get("userId").toString());
            String tenantId = (String) data.get("tenantId");

            SysUserVo user = TenantHelper.dynamic(tenantId,
                () -> userMapper.selectVoOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUserId, userId)));

            if (user == null) {
                return R.fail("用户不存在");
            }

            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("user", buildUserInfo(user));

            return R.ok(result);

        } catch (Exception e) {
            log.error("[SSO] 获取用户信息异常", e);
            return R.fail("获取用户信息失败");
        }
    }

    // ==================== 私有方法 ====================

    /**
     * 20260324-陈伟华-生成 SSO Token
     */
    private String generateSsoToken(Long userId, String username) {
        String tokenData = userId + ":" + username + ":" + System.currentTimeMillis()
            + ":" + java.util.UUID.randomUUID().toString().replace("-", "");
        return java.util.Base64.getEncoder().encodeToString(tokenData.getBytes());
    }

    /**
     * 20260325+陈伟华-构建用户信息（统一版本）
     * SysUserVo 字段：userId, userName, nickName, email, phonenumber, avatar, roles
     * SysUserVo 无 getPermissions()，通过 ISysMenuService 获取
     */
    private Map<String, Object> buildUserInfo(SysUserVo user) {
        Map<String, Object> userInfo = new HashMap<>();
        userInfo.put("userId", user.getUserId());
        userInfo.put("username", user.getUserName());
        userInfo.put("name", user.getNickName());
        userInfo.put("avatar", user.getAvatar());
        userInfo.put("email", user.getEmail());
        userInfo.put("mobile", user.getPhonenumber());
        userInfo.put("roles", user.getRoles());
        // 20260325+陈伟华-修正：SysUserVo 无 getPermissions()，通过 ISysMenuService 获取
        userInfo.put("perms", menuService.selectMenuPermsByUserId(user.getUserId()));
        return userInfo;
    }

    /**
     * 20260325+陈伟华-构建 LoginUser 的用户信息
     * LoginUser 字段：userId, username, nickname, menuPermission, rolePermission, roles
     */
    private Map<String, Object> buildUserInfo(LoginUser loginUser) {
        Map<String, Object> userInfo = new HashMap<>();
        userInfo.put("userId", loginUser.getUserId());
        userInfo.put("username", loginUser.getUsername());
        userInfo.put("name", loginUser.getNickname());
        // 20260325+陈伟华-LoginUser 无 avatar 字段
        userInfo.put("avatar", null);
        userInfo.put("roles", loginUser.getRoles());
        // 20260325+陈伟华-合并 menuPermission + rolePermission
        userInfo.put("perms", buildPermissions(loginUser));
        return userInfo;
    }

    private java.util.Set<String> buildPermissions(LoginUser loginUser) {
        java.util.Set<String> perms = new java.util.HashSet<>();
        if (loginUser.getMenuPermission() != null) {
            perms.addAll(loginUser.getMenuPermission());
        }
        if (loginUser.getRolePermission() != null) {
            perms.addAll(loginUser.getRolePermission());
        }
        return perms;
    }
}

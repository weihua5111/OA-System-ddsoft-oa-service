package org.flowengine.common.satoken.utils;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.ObjectUtil;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.constant.TenantConstants;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.enums.UserType;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.core.utils.SpringUtils;

import java.io.Serializable;
import java.util.Set;


/**
 * 登录鉴权助手
 * <p>
 * user_type 为 用户类型 同一个用户表 可以有多种用户类型 例如 pc,app
 * deivce 为 设备类型 同一个用户类型 可以有 多种设备类型 例如 web,ios
 * 可以组成 用户类型与设备类型多对多的 权限灵活控制
 * <p>
 * 多用户体系 针对 多种用户类型 但权限控制不一致
 * 可以组成 多用户类型表与多设备类型 分别控制权限
 *
 */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class LoginHelper {

    public static final String LOGIN_USER_KEY = "loginUser";
    public static final String TENANT_KEY = "tenantId";
    public static final String USER_KEY = "userId";
    public static final String USER_NAME_KEY = "userName";
    /**
     * 用户昵称（中文名）在 token extra 里的键。
     *
     * <p>：这个键此前只在读侧出现（{@link #getNickName()} 与
     * {@code rebuildLoginUserFromExtra}），写侧的 {@link #login} 从未写入，
     * 于是 {@code getNickName()} 对所有登录恒返回 null。合同任务评论人、工单申请人、
     * 变更申请/审批人等 30 余处业务代码依赖它落库留痕，页面上就是一片空白。
     * 常量在此钉死，读写共用一个键名，避免再次出现「读一个不存在的键」。</p>
     */
    public static final String NICK_NAME_KEY = "nickName";
    public static final String DEPT_KEY = "deptId";
    public static final String DEPT_NAME_KEY = "deptName";
    public static final String DEPT_CATEGORY_KEY = "deptCategory";
    public static final String CLIENT_KEY = "clientid";
    // flowengine 代码的别名
    public static final String DEPT_ID_KEY = DEPT_KEY;
    // 浏览器、操作系统、登录IP、登录地点、设备类型
    public static final String BROWSER_KEY = "browser";
    public static final String OS_KEY = "os";
    public static final String IPADDR_KEY = "ipaddr";
    public static final String LOGIN_LOCATION_KEY = "loginLocation";
    public static final String DEVICE_TYPE_KEY = "deviceType";

    private static final String SESSION_KEY_PREFIX = "satoken:session:";

    /**
     * 续期标记：当前线程的这次 login 只是换发 token，不算一次新的登录
     * <p>用 ThreadLocal 而不是写进 token extra —— extra 会跟随 SaSession 复用，
     * 一旦残留 true，同 token 上的下一次真登录也会被误判成续期，登录日志就会静默丢失。</p>
     */
    private static final ThreadLocal<Boolean> RENEWAL = new ThreadLocal<>();

    /** run-as 覆盖身份：仅在 runAs(...) 作用域内的当前线程有效，用于以申请人身份执行（不伪造 Sa-Token 会话）。 */
    private static final ThreadLocal<LoginUser> RUN_AS = new ThreadLocal<>();

    /** 当前线程是否处于 runAs 覆盖作用域。 */
    public static boolean isRunAs() {
        return RUN_AS.get() != null;
    }

    /**
     * 在 runAs 覆盖身份下执行 work：作用域内本类所有身份读取方法优先返回 override（不读写 Sa-Token 会话），
     * 结束（含异常）立即恢复线程原值或清除，避免线程复用串身份。
     */
    public static <T> T runAs(LoginUser override, java.util.function.Supplier<T> work) {
        LoginUser prev = RUN_AS.get();
        if (override != null) {
            RUN_AS.set(override);
        } else {
            RUN_AS.remove();
        }
        try {
            return work.get();
        } finally {
            if (prev != null) {
                RUN_AS.set(prev);
            } else {
                RUN_AS.remove();
            }
        }
    }

    /**
     * 登录系统 基于 设备类型
     * 针对相同用户体系不同设备
     * 修复：Mixin 模式下 Session 不持久化，改用 SaTokenDao 直接写 Redis
     *
     * @param loginUser 登录用户信息
     * @param model     配置参数
     */
    public static void login(LoginUser loginUser, SaLoginParameter model) {
        login(loginUser.getLoginId(), loginUser, model);
    }

    /**
     * 登录系统（支持自定义 loginId）
     * 新增：支持 XcxLoginUser 等继承自 LoginUser 的子类
     *
     * @param loginId   登录标识
     * @param loginUser 登录用户信息
     * @param model     配置参数
     */
    @SuppressWarnings("unchecked")
    public static void login(String loginId, LoginUser loginUser, SaLoginParameter model) {
        login((Object) loginId, loginUser, model);
    }

    /**
     * 登录系统（支持自定义 loginId）
     * 新增：支持 XcxLoginUser 等继承自 LoginUser 的子类
     *
     * @param loginId   登录标识
     * @param loginUser 登录用户信息
     * @param model     配置参数
     */
    @SuppressWarnings("unchecked")
    public static void login(Object loginId, LoginUser loginUser, SaLoginParameter model) {
        model = ObjectUtil.defaultIfNull(model, new SaLoginParameter());
        // deviceType 改走 sa-token 原生字段——1.46 起它是 JWT payload 保留字，
        // 再塞进 extra 会抛 SaJwtException「extraData 不可包含保留字段：deviceType」。
        if (loginUser.getDeviceType() != null) {
            model.setDeviceType(loginUser.getDeviceType());
        }
        StpUtil.login(loginId,
            model.setExtra(TENANT_KEY, loginUser.getTenantId())
                .setExtra(USER_KEY, loginUser.getUserId())
                .setExtra(USER_NAME_KEY, loginUser.getUsername())
                // 昵称必须随 extra 写入，否则 getNickName() 恒为 null，
                // 所有「谁操作的」留痕（合同评论人、工单申请人、变更审批人等）都会落库成空。
                .setExtra(NICK_NAME_KEY, loginUser.getNickname())
                .setExtra(DEPT_KEY, loginUser.getDeptId())
                .setExtra(DEPT_NAME_KEY, loginUser.getDeptName())
                .setExtra(DEPT_CATEGORY_KEY, loginUser.getDeptCategory())
                // clientid 必须写 clientId：前端在 clientid 头/查询参数里送的是
                // VITE_APP_CLIENT_ID（32 位 hex），写 clientKey（"pc"）会让
                // PlusWebSocketInterceptor 的客户端ID一致性校验拒掉握手。
                // 调用方已显式设过 CLIENT_KEY 时保留其值（SSO 用 appId 区分来源）。
                .setExtra(CLIENT_KEY, resolveClientIdForToken(loginUser, model))
                // 存储浏览器、操作系统、登录IP、登录地点、设备类型
                .setExtra(BROWSER_KEY, loginUser.getBrowser())
                .setExtra(OS_KEY, loginUser.getOs())
                .setExtra(IPADDR_KEY, loginUser.getIpaddr())
                .setExtra(LOGIN_LOCATION_KEY, loginUser.getLoginLocation())
        );
        // Mixin 模式下 Session.set() 不持久化，直接写入 Redis
        cacheLoginUser(loginUser);
    }

    /**
     * 续期登录：只换发新 token，不视为一次新的登录
     * <p>
     * 与 {@link #login(LoginUser, SaLoginParameter)} 的唯一差别是不触发登录日志。
     * access token 到期后前端会静默调用 {@code /auth/refresh}，SSO 门户也会定时调
     * {@code /fe/sso/admin/api/refresh}，若都按新登录处理，sys_logininfor 会被
     * "登录成功"刷屏（实测同一分钟内 4 条），既淹没有效审计信息，也让登录次数统计失真。
     * <p>
     * 在线用户信息仍然刷新（token 值与 TTL 都会变，不写会让监控里看不到活跃会话），
     * 只是不再重复记审计日志。
     */
    public static void renew(LoginUser loginUser, SaLoginParameter model) {
        RENEWAL.set(Boolean.TRUE);
        try {
            login(loginUser, model);
        } finally {
            // Tomcat 线程是复用的，不清理会让该线程后续的真登录也被当成续期
            RENEWAL.remove();
        }
    }

    /**
     * 当前线程的这次登录调用是否为续期
     */
    public static boolean isRenewal() {
        return Boolean.TRUE.equals(RENEWAL.get());
    }

    /**
     * 决定写进 token extra 的 clientid。
     *
     * <p>extra 的 clientid 语义是 {@code sys_client.client_id}（32 位十六进制），
     * 前端每次请求带的 clientid 头与查询参数都取自它，握手校验也按它比对，
     * 写成 clientKey（"pc" / "app"）会导致长连接被拒。</p>
     *
     * <p>取值优先级：调用方显式设置的 CLIENT_KEY &gt; loginUser.clientId。
     * 第一条让 SSO 入口能按 appId 区分登录来源。</p>
     *
     * <p>两条都取不到时返回 null（不写 extra），而不是回退到 clientKey ——
     * 回退会静默复现上面那个口径错乱的 bug，让新增的调用方在毫不知情的情况下
     * 再次踩中；返回 null 则让「没有 clientId」成为一个显式状态，
     * 校验侧会按 clientId 缺失的既有分支处理。</p>
     *
     * <p>开发时间：2026-10-05
     * 作者：chenweihua</p>
     */
    private static Object resolveClientIdForToken(LoginUser loginUser, SaLoginParameter model) {
        Object preset = model.getExtra(CLIENT_KEY);
        if (preset instanceof CharSequence text && !text.toString().isBlank()) {
            return preset;
        }
        if (loginUser.getClientId() != null && !loginUser.getClientId().isBlank()) {
            return loginUser.getClientId();
        }
        return null;
    }

    /**
     * 以当前 token 为键把 LoginUser 写入 Redis，TTL 对齐 token 有效期
     * 从 login() 抽出，供 login() 与各 AuthStrategy 共用。
     * 原各处用两参 setCacheObject 永不过期，实测累积 45 个失效 token 的会话键
     * （TTL=-1），既泄漏内存也让脏读难定位。timeout=-1（永久 token）保持不设过期。
     * 必须在 StpUtil.login(...) 之后调用，依赖当前上下文的 token。
     */
    public static void cacheLoginUser(LoginUser loginUser) {
        String token = StpUtil.getTokenValue();
        if (token == null) {
            return;
        }
        long ttl = StpUtil.getTokenTimeout();
        if (ttl > 0) {
            RedisUtils.setCacheObject(SESSION_KEY_PREFIX + token, loginUser, ttl, java.util.concurrent.TimeUnit.SECONDS);
        } else {
            RedisUtils.setCacheObject(SESSION_KEY_PREFIX + token, loginUser);
        }
    }

    /**
     * 获取用户(多级缓存)
     * 修复：兼容 login() 存 Redis 时新旧两种 key 格式
     * 修复：rebuildLoginUserFromExtra() 只重建基本字段，权限字段从 DB 查询补全
     */
    @SuppressWarnings("unchecked")
    public static <T extends LoginUser> T getLoginUser() {
        LoginUser ra = RUN_AS.get();
        if (ra != null) {
            return (T) ra;
        }
        try {
            String token = StpUtil.getTokenValue();
            if (token != null) {
                // Redis 读取（直接存 LoginUser 的新格式）
                Object user = RedisUtils.getCacheObject(SESSION_KEY_PREFIX + token);
                if (user != null) {
                    // 如果是 SaSession 包装对象，提取内部 loginUser
                    if (user instanceof LoginUser lu) {
                        return (T) lu;
                    }
                    // 否则反射提取
                    T extracted = extractLoginUser(user);
                    if (extracted != null) {
                        return extracted;
                    }
                }
            }
        } catch (Exception e) {
            // Redis 读取失败，尝试其他方式
        }

        // 兜底：从 token extra 重建（基本字段）+ DB 查询（补全权限）
        return rebuildLoginUserFromExtra();
    }

    /**
     * 从 SaSession 或其他包装对象中提取 LoginUser
     * 新增：兼容旧 key 格式（SaSession 包装）
     */
    @SuppressWarnings("unchecked")
    private static <T extends LoginUser> T extractLoginUser(Object session) {
        if (session == null) {
            return null;
        }
        // 如果本身就是 LoginUser 类型
        if (session instanceof LoginUser lu) {
            return (T) lu;
        }
        // 反射读取 SaSession 的 loginUser 字段
        try {
            java.lang.reflect.Field field = session.getClass().getDeclaredField("loginUser");
            field.setAccessible(true);
            Object loginUser = field.get(session);
            if (loginUser instanceof LoginUser lu) {
                return (T) lu;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /**
     * 从 token extra 属性重建 LoginUser，并从 DB 查询补全权限字段
     * 修复：原有 rebuild 只重建基本字段，现在补充权限查询
     * 新增：补充 browser、os、ipaddr、loginLocation、deviceType 字段
     * 兑现 20260508 注释——当时实际未写入权限查询，重建出的
     * LoginUser 权限恒为 null，是 superadmin 稳定 403 的根因之一。补全权限并回写
     * Redis（TTL 对齐 token），每个会话只查一次库；回源失败仅降级，不影响基础字段返回。
     */
    @SuppressWarnings("unchecked")
    private static <T extends LoginUser> T rebuildLoginUserFromExtra() {
        try {
            Object userIdObj = getExtra(USER_KEY);
            if (userIdObj == null) {
                return null;
            }

            String loginId = StpUtil.getLoginIdAsString();
            String userType = parseUserType(loginId);
            Long userId = Convert.toLong(userIdObj);

            LoginUser loginUser = new LoginUser();
            loginUser.setUserId(userId);
            loginUser.setUsername(Convert.toStr(getExtra(USER_NAME_KEY)));
            loginUser.setNickname(Convert.toStr(getExtra(NICK_NAME_KEY)));
            loginUser.setDeptId(Convert.toLong(getExtra(DEPT_KEY)));
            loginUser.setDeptName(Convert.toStr(getExtra(DEPT_NAME_KEY)));
            loginUser.setDeptCategory(Convert.toStr(getExtra(DEPT_CATEGORY_KEY)));
            loginUser.setTenantId(Convert.toStr(getExtra(TENANT_KEY)));
            loginUser.setUserType(userType);
            // 补充浏览器、操作系统、登录IP、登录地点、设备类型
            loginUser.setBrowser(Convert.toStr(getExtra(BROWSER_KEY)));
            loginUser.setOs(Convert.toStr(getExtra(OS_KEY)));
            loginUser.setIpaddr(Convert.toStr(getExtra(IPADDR_KEY)));
            loginUser.setLoginLocation(Convert.toStr(getExtra(LOGIN_LOCATION_KEY)));
            loginUser.setDeviceType(StpUtil.getLoginDeviceType());
            // clientid extra 存的是 clientId（sys_client.client_id，32 位十六进制），
            // 不是 clientKey（"pc" / "app"）。重建时只回填 clientId；
            // 绝不能顺手也塞进 clientKey —— 那个字段的语义是 sys_client.client_key，
            // 一旦被 32 位 hex 覆盖，/auth/refresh 返回给前端的 clientId 就与登录时不一致，
            // 而且这里返回的对象随后会被 fillPermissionFromDb 回写 Redis 让污染持久化。
            loginUser.setClientId(Convert.toStr(getExtra(CLIENT_KEY)));
            // 补全权限字段（独立容错，见方法内注释）
            fillPermissionFromDb(loginUser);

            return (T) loginUser;
        } catch (Exception e) {
            log.warn("[LoginHelper] rebuildLoginUserFromExtra 失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 从 DB 补全会话重建用户的菜单/角色权限，并回写 Redis
     * - 按 loginUser.userId 显式查询，不读当前会话，与 SaPermissionImpl 无递归风险；
     * - 权限是鉴权正确性数据，查询失败必须留下日志；但整体 catch 后仅降级为
     *   "无权限会话"（等价修复前行为），绝不让重建返回 null 把已登录用户挡在门外；
     * - 回写 Redis TTL 对齐 token 剩余有效期，避免每次请求都触发本方法查库。
     */
    private static void fillPermissionFromDb(LoginUser loginUser) {
        try {
            org.flowengine.common.core.service.PermissionService permissionService =
                SpringUtils.getBean(org.flowengine.common.core.service.PermissionService.class);
            Long userId = loginUser.getUserId();
            loginUser.setMenuPermission(permissionService.getMenuPermission(userId));
            loginUser.setRolePermission(permissionService.getRolePermission(userId));
            // 回写缓存：下次同 token 请求直接命中 Redis 完整会话，不再走本兜底路径
            String token = StpUtil.getTokenValue();
            if (token != null) {
                long ttl = StpUtil.getTokenTimeout();
                if (ttl > 0) {
                    RedisUtils.setCacheObject(SESSION_KEY_PREFIX + token, loginUser, ttl, java.util.concurrent.TimeUnit.SECONDS);
                } else {
                    RedisUtils.setCacheObject(SESSION_KEY_PREFIX + token, loginUser);
                }
            }
        } catch (Exception e) {
            log.warn("[LoginHelper] 会话重建补全权限失败，降级为基础会话: userId={}, error={}",
                loginUser.getUserId(), e.getMessage());
        }
    }

    /**
     * 从 loginId 解析用户类型
     * loginId 格式: "userType:userId" 或直接是 userId
     */
    private static String parseUserType(String loginId) {
        if (loginId == null) {
            return null;
        }
        int colonIndex = loginId.indexOf(':');
        if (colonIndex > 0) {
            return loginId.substring(0, colonIndex);
        }
        return null;
    }

    /**
     * 获取用户基于token
     */
    @SuppressWarnings("unchecked")
    public static <T extends LoginUser> T getLoginUser(String token) {
        if (token == null) {
            return null;
        }
        Object user = RedisUtils.getCacheObject(SESSION_KEY_PREFIX + token);
        if (user != null) {
            if (user instanceof LoginUser lu) {
                return (T) lu;
            }
            return extractLoginUser(user);
        }
        return null;
    }

    /**
     * 获取当前登录用户的数据库主键。
     *
     * <p>新登录产生的 Token 会在 Extra 中保存 userId，可以直接读取。历史 Token 或部分
     * Mixin 登录场景可能没有该 Extra，但登录标识仍为 {@code sys_user:1} 这类
     * “用户类型:用户ID”格式。此处增加登录标识兜底解析，避免已登录请求得到 null，
     * 进而把空用户 ID 写入业务表。</p>
     *
     * @return 用户数据库主键；未登录或登录标识非法时返回 null
     */
    public static Long getUserId() {
        LoginUser ra = RUN_AS.get();
        if (ra != null) {
            return ra.getUserId();
        }
        Long userId = Convert.toLong(getExtra(USER_KEY));
        if (userId != null) {
            return userId;
        }
        try {
            String loginId = StpUtil.getLoginIdAsString();
            if (loginId == null || loginId.isBlank()) {
                return null;
            }
            int separatorIndex = loginId.lastIndexOf(':');
            String numericId = separatorIndex >= 0 ? loginId.substring(separatorIndex + 1) : loginId;
            return Convert.toLong(numericId);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 获取当前登录用户数据库主键的字符串形式。
     */
    public static String getUserIdStr() {
        return Convert.toStr(getUserId());
    }

    /**
     * 获取用户账户
     */
    public static String getUsername() {
        LoginUser ra = RUN_AS.get();
        if (ra != null) {
            return ra.getUsername();
        }
        return Convert.toStr(getExtra(USER_NAME_KEY));
    }

    // flowengine 代码，nickname 字段名与 LoginUser.nickname 对应
    // 补 Redis 兜底。本次修复之前签发的 token 里没有 nickName extra，
    // 而前端仍带着旧 token 请求（重启后端不会换 token），只读 extra 会让这些会话写进业务的
    // 操作人姓名继续是空。登录时 cacheLoginUser 已把含昵称的 LoginUser 存进 Redis，
    // 取不到 extra 时按同一口径回读，与 getTenantId() 保持一致。
    public static String getNickName() {
        LoginUser ra = RUN_AS.get();
        if (ra != null) {
            return ra.getNickname();
        }
        String nickName = Convert.toStr(getExtra(NICK_NAME_KEY));
        if (nickName != null && !nickName.isEmpty()) {
            return nickName;
        }
        // 20261215：无 SaToken 上下文的线程（定时任务、异步回调）里 getTokenValue 会抛
        // SaTokenContextException，而 getUserId()/getTenantId()/getExtra() 都是容错返回 null 的；
        // 口径不一致会让调用方的整条业务链被打断（PM 08:40 问题超期升级任务即因此整体中断）。
        String token;
        try {
            token = StpUtil.getTokenValue();
        } catch (Exception e) {
            return nickName;
        }
        if (token == null) {
            return nickName;
        }
        try {
            Object user = RedisUtils.getCacheObject(SESSION_KEY_PREFIX + token);
            if (user instanceof LoginUser loginUser && loginUser.getNickname() != null) {
                return loginUser.getNickname();
            }
        } catch (Exception ignored) {
            // Redis 不可用时退回 extra 的值（可能为 null），不放大故障
        }
        return nickName;
    }

    /**
     * 获取租户ID
     * 从Redis存储的LoginUser中读取租户ID，避免依赖SaToken的extra参数
     */
    public static String getTenantId() {
        LoginUser ra = RUN_AS.get();
        if (ra != null) {
            return ra.getTenantId();
        }
        try {
            String token = StpUtil.getTokenValue();
            if (token != null) {
                Object user = RedisUtils.getCacheObject(SESSION_KEY_PREFIX + token);
                if (user instanceof LoginUser loginUser) {
                    return loginUser.getTenantId();
                }
            }
        } catch (Exception e) {
            // 静默处理异常
        }
        return null;
    }

    /**
     * 获取部门ID
     */
    public static Long getDeptId() {
        LoginUser ra = RUN_AS.get();
        if (ra != null) {
            return ra.getDeptId();
        }
        return Convert.toLong(getExtra(DEPT_KEY));
    }

    /**
     * 获取部门名
     */
    public static String getDeptName() {
        LoginUser ra = RUN_AS.get();
        if (ra != null) {
            return ra.getDeptName();
        }
        return Convert.toStr(getExtra(DEPT_NAME_KEY));
    }

    /**
     * 获取部门类别编码
     */
    public static String getDeptCategory() {
        LoginUser ra = RUN_AS.get();
        if (ra != null) {
            return ra.getDeptCategory();
        }
        return Convert.toStr(getExtra(DEPT_CATEGORY_KEY));
    }

    /**
     * 获取浏览器类型
     */
    public static String getBrowser() {
        return Convert.toStr(getExtra(BROWSER_KEY));
    }

    /**
     * 获取操作系统
     */
    public static String getOs() {
        return Convert.toStr(getExtra(OS_KEY));
    }

    /**
     * 获取登录IP地址
     */
    public static String getIpaddr() {
        return Convert.toStr(getExtra(IPADDR_KEY));
    }

    /**
     * 获取登录地点
     */
    public static String getLoginLocation() {
        return Convert.toStr(getExtra(LOGIN_LOCATION_KEY));
    }

    /**
     * 获取设备类型
     */
    public static String getDeviceType() {
        return StpUtil.getLoginDeviceType();
    }

    /**
     * 获取当前 Token 的扩展信息
     *
     * @param key 键值
     * @return 对应的扩展数据
     */
    private static Object getExtra(String key) {
        try {
            return StpUtil.getExtra(key);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 获取用户类型
     */
    public static UserType getUserType() {
        String loginType = StpUtil.getLoginIdAsString();
        return UserType.getUserType(loginType);
    }

    /**
     * 是否为超级管理员
     *
     * @param userId 用户ID
     * @return 结果
     */
    public static boolean isSuperAdmin(Long userId) {
        return SystemConstants.SUPER_ADMIN_ID.equals(userId);
    }

    /**
     * 是否为超级管理员
     *
     * @return 结果
     */
    public static boolean isSuperAdmin() {
        return isSuperAdmin(getUserId());
    }

    /**
     * 是否为管理员（兼容旧版 LoginHelper API，等价于超级管理员判断）
     *
     * @return 结果
     */
    public static boolean isAdmin() {
        return isSuperAdmin(getUserId());
    }

    /**
     * 是否为租户管理员
     *
     * @param rolePermission 角色权限标识组
     * @return 结果
     */
    public static boolean isTenantAdmin(Set<String> rolePermission) {
        if (CollUtil.isEmpty(rolePermission)) {
            return false;
        }
        return rolePermission.contains(TenantConstants.TENANT_ADMIN_ROLE_KEY);
    }

    /**
     * 是否为租户管理员
     *
     * @return 结果
     */
    public static boolean isTenantAdmin() {
        LoginUser loginUser = getLoginUser();
        if (loginUser == null) {
            return false;
        }
        return Convert.toBool(isTenantAdmin(loginUser.getRolePermission()));
    }

    /**
     * 20261227-chenweihua：检查当前用户是否持有指定权限码。
     * <p>与 {@code @SaCheckPermission} 同源（SaPermissionImpl + 超管 *:*:* 兼容覆写），
     * 无登录上下文时返回 false，不让权限判定因上下文缺失而放宽。</p>
     */
    public static boolean hasPermission(String permission) {
        if (permission == null || permission.isBlank()) {
            return false;
        }
        try {
            return StpUtil.hasPermission(permission);
        } catch (Exception e) {
            log.warn("[LoginHelper] 权限判定失败: permission={}, err={}", permission, e.getMessage());
            return false;
        }
    }

    /**
     * 检查当前用户是否已登录
     *
     * @return 结果
     */
    public static boolean isLogin() {
        try {
            StpUtil.checkLogin();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

}

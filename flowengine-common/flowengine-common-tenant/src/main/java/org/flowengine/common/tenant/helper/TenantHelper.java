package org.flowengine.common.tenant.helper;

import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.model.SaStorage;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.plugins.IgnoreStrategy;
import com.baomidou.mybatisplus.core.plugins.InterceptorIgnoreHelper;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.GlobalConstants;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.core.utils.reflect.ReflectUtils;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;

import java.util.Stack;
import java.util.function.Supplier;

/**
 * 租户助手
 *
 * @author 陈伟华
 */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class TenantHelper {

    private static final String DYNAMIC_TENANT_KEY = GlobalConstants.GLOBAL_REDIS_KEY + "dynamicTenant";

    /**
     * 请求级租户号记忆化的存储键。
     *
     * <p>20261111-chenweihua：存在 SaToken 的请求存储（SaStorage）里，随请求销毁，
     * 只在「同一次请求内」去重，不跨请求、不跨用户，因此不涉及数据新鲜度问题。</p>
     */
    private static final String REQUEST_TENANT_KEY = "requestTenantId";

    private static final ThreadLocal<String> TEMP_DYNAMIC_TENANT = new ThreadLocal<>();

    private static final ThreadLocal<Stack<Integer>> REENTRANT_IGNORE = ThreadLocal.withInitial(Stack::new);

    /**
     * 租户功能是否启用
     */
    public static boolean isEnable() {
        return Convert.toBool(SpringUtils.getProperty("tenant.enable"), false);
    }

    private static IgnoreStrategy getIgnoreStrategy() {
        Object ignoreStrategyLocal = ReflectUtils.getStaticFieldValue(ReflectUtils.getField(InterceptorIgnoreHelper.class, "IGNORE_STRATEGY_LOCAL"));
        if (ignoreStrategyLocal instanceof ThreadLocal<?> IGNORE_STRATEGY_LOCAL) {
            if (IGNORE_STRATEGY_LOCAL.get() instanceof IgnoreStrategy ignoreStrategy) {
                return ignoreStrategy;
            }
        }
        return null;
    }

    /**
     * 开启忽略租户(开启后需手动调用 {@link #disableIgnore()} 关闭)
     */
    private static void enableIgnore() {
        IgnoreStrategy ignoreStrategy = getIgnoreStrategy();
        if (ObjectUtil.isNull(ignoreStrategy)) {
            InterceptorIgnoreHelper.handle(IgnoreStrategy.builder().tenantLine(true).build());
        } else {
            ignoreStrategy.setTenantLine(true);
        }
        Stack<Integer> reentrantStack = REENTRANT_IGNORE.get();
        reentrantStack.push(reentrantStack.size() + 1);
    }

    /**
     * 关闭忽略租户
     */
    private static void disableIgnore() {
        IgnoreStrategy ignoreStrategy = getIgnoreStrategy();
        if (ObjectUtil.isNotNull(ignoreStrategy)) {
            boolean noOtherIgnoreStrategy = !Boolean.TRUE.equals(ignoreStrategy.getDynamicTableName())
                && !Boolean.TRUE.equals(ignoreStrategy.getBlockAttack())
                && !Boolean.TRUE.equals(ignoreStrategy.getIllegalSql())
                && !Boolean.TRUE.equals(ignoreStrategy.getDataPermission())
                && CollectionUtil.isEmpty(ignoreStrategy.getOthers());
            Stack<Integer> reentrantStack = REENTRANT_IGNORE.get();
            boolean empty = reentrantStack.isEmpty() || reentrantStack.pop() == 1;
            if (noOtherIgnoreStrategy && empty) {
                InterceptorIgnoreHelper.clearIgnoreStrategy();
            } else if (empty) {
                ignoreStrategy.setTenantLine(false);
            }
        }
    }

    /**
     * 在忽略租户中执行
     *
     * @param handle 处理执行方法
     */
    public static void ignore(Runnable handle) {
        enableIgnore();
        try {
            handle.run();
        } finally {
            disableIgnore();
        }
    }

    /**
     * 在忽略租户中执行
     *
     * @param handle 处理执行方法
     */
    public static <T> T ignore(Supplier<T> handle) {
        enableIgnore();
        try {
            return handle.get();
        } finally {
            disableIgnore();
        }
    }

    public static void setDynamic(String tenantId) {
        setDynamic(tenantId, false);
    }

    /**
     * 设置动态租户(一直有效 需要手动清理)
     * <p>
     * 如果为未登录状态下 那么只在当前线程内生效
     *
     * @param tenantId 租户id
     * @param global   是否全局生效
     */
    public static void setDynamic(String tenantId, boolean global) {
        if (!isEnable()) {
            return;
        }
        // 20261111-chenweihua：动态租户被改写，请求级租户号记忆化必须失效
        invalidateRequestTenant();
        // SaToken 上下文未初始化时，视为未登录状态
        if (!isSaTokenContextReady() || !LoginHelper.isLogin() || !global) {
            TEMP_DYNAMIC_TENANT.set(tenantId);
            return;
        }
        String cacheKey = DYNAMIC_TENANT_KEY + ":" + LoginHelper.getUserId();
        RedisUtils.setCacheObject(cacheKey, tenantId);
        SaHolder.getStorage().set(cacheKey, tenantId);
    }

    /**
     * 获取动态租户(一直有效 需要手动清理)
     * <p>
     * 如果为未登录状态下 那么只在当前线程内生效
     */
    public static String getDynamic() {
        if (!isEnable()) {
            return null;
        }
        // SaToken 上下文未初始化时（如启动时），视为未登录状态
        if (!isSaTokenContextReady() || !LoginHelper.isLogin()) {
            return TEMP_DYNAMIC_TENANT.get();
        }
        // 如果线程内有值 优先返回
        String tenantId = TEMP_DYNAMIC_TENANT.get();
        if (StringUtils.isNotBlank(tenantId)) {
            return tenantId;
        }
        SaStorage storage = SaHolder.getStorage();
        String cacheKey = DYNAMIC_TENANT_KEY + ":" + LoginHelper.getUserId();
        tenantId = storage.getString(cacheKey);
        // 如果为 -1 说明已经查过redis并且不存在值 则直接返回null
        if (StringUtils.isNotBlank(tenantId)) {
            return tenantId.equals("-1") ? null : tenantId;
        }
        tenantId = RedisUtils.getCacheObject(cacheKey);
        storage.set(cacheKey, StringUtils.isBlank(tenantId) ? "-1" : tenantId);
        return tenantId;
    }

    /**
     * 检查 SaToken 上下文是否已初始化
     */
    private static boolean isSaTokenContextReady() {
        try {
            SaHolder.getStorage();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 清除动态租户
     */
    public static void clearDynamic() {
        if (!isEnable()) {
            return;
        }
        // 20261111-chenweihua：动态租户被清除，请求级租户号记忆化必须失效
        invalidateRequestTenant();
        // SaToken 上下文未初始化时，视为未登录状态
        if (!isSaTokenContextReady() || !LoginHelper.isLogin()) {
            TEMP_DYNAMIC_TENANT.remove();
            return;
        }
        TEMP_DYNAMIC_TENANT.remove();
        String cacheKey = DYNAMIC_TENANT_KEY + ":" + LoginHelper.getUserId();
        RedisUtils.deleteObject(cacheKey);
        SaHolder.getStorage().delete(cacheKey);
    }

    /**
     * 在动态租户中执行
     *
     * @param handle 处理执行方法
     */
    public static void dynamic(String tenantId, Runnable handle) {
        setDynamic(tenantId);
        try {
            handle.run();
        } finally {
            clearDynamic();
        }
    }

    /**
     * 在动态租户中执行
     *
     * @param handle 处理执行方法
     */
    public static <T> T dynamic(String tenantId, Supplier<T> handle) {
        setDynamic(tenantId);
        try {
            return handle.get();
        } finally {
            clearDynamic();
        }
    }

    /**
     * 获取当前租户id(动态租户优先)
     *
     * <p>20261111-chenweihua-性能优化：请求级记忆化。</p>
     *
     * <p>【为什么必须加这一层】MyBatis-Plus 的租户拦截器在改写一条 SQL 时，会对语句里
     * <b>每一个表引用</b>回调 {@code PlusTenantLineHandler.ignoreTable()} 与
     * {@code getTenantId()}，而这两个方法最终都走到这里。原实现每次都穿透到
     * {@link LoginHelper#getTenantId()}（Redis GET + LoginUser 反序列化）和
     * {@link LoginHelper#isLogin()}（SaToken 取 token），于是一条含 10 个表引用的统计 SQL
     * 要读十几次 Redis；待办页一次加载会打 5~10 条 SQL，
     * 实测 /workflow/task/counts 271ms~1543ms 而数据库执行只要 0.5ms。</p>
     *
     * <p>【为什么不是业务缓存】记忆化结果写在 SaToken 的请求存储里，生命周期等于本次请求，
     * 请求结束即销毁；同一请求内租户号不可能变化（动态租户变更会显式让记忆化失效，
     * 见 {@link #setDynamic(String, boolean)} 与 {@link #clearDynamic()}）。
     * 因此既不跨用户复用，也不会返回过期数据，只是把「一次请求内几十次重复解析」
     * 收敛成一次。</p>
     *
     * <p>【无上下文线程】定时任务、异步线程没有 SaToken 请求存储，读写会抛异常，
     * 这些线程退化为逐次解析，行为与改动前完全一致。</p>
     */
    public static String getTenantId() {
        if (!isEnable()) {
            log.debug("租户功能未启用");
            return null;
        }

        // 1. 请求级记忆化：本请求已解析出非空租户号就直接返回
        SaStorage storage = currentStorage();
        if (storage != null) {
            String cached = storage.getString(REQUEST_TENANT_KEY);
            if (StringUtils.isNotBlank(cached)) {
                return cached;
            }
        }

        // 2. 首次解析
        String tenantId = resolveTenantId();

        // 3. 只记忆化「非空」结果。
        //    空结果不缓存是有意为之：登录接口在同一个请求里会先无登录态解析一次、登录成功后再解析，
        //    若把空值也记下来，登录后的查询会一直拿到 null 而落到默认租户。
        //    空值场景本身就少（多出现在开放接口/定时任务），保持原来的逐次解析即可。
        if (storage != null && StringUtils.isNotBlank(tenantId)) {
            storage.set(REQUEST_TENANT_KEY, tenantId);
        }
        return tenantId;
    }

    /**
     * 真正的租户号解析逻辑（动态租户 → LoginHelper → SaToken extra 兜底）。
     *
     * <p>20260908-陈伟华-添加详细日志诊断租户ID获取失败问题；
     * 20260908-陈伟华-修复：增加从 SaToken extra 直接获取租户ID的兜底逻辑。</p>
     */
    private static String resolveTenantId() {
        // 1. 优先从动态租户获取
        String tenantId = TenantHelper.getDynamic();
        if (StringUtils.isNotBlank(tenantId)) {
            log.debug("从动态租户获取到租户ID: {}", tenantId);
            return tenantId;
        }

        // 2. 从LoginHelper获取
        tenantId = LoginHelper.getTenantId();
        if (StringUtils.isNotBlank(tenantId)) {
            log.debug("从LoginHelper获取到租户ID: {}", tenantId);
            return tenantId;
        }

        // 3. 兜底：直接从SaToken extra获取（修复LoginHelper.getTenantId()失败的情况）
        if (LoginHelper.isLogin()) {
            try {
                Object tenantIdObj = StpUtil.getExtra(LoginHelper.TENANT_KEY);
                if (tenantIdObj != null) {
                    tenantId = String.valueOf(tenantIdObj);
                    log.warn("从SaToken extra兜底获取到租户ID: {}, 登录状态: true", tenantId);
                    return tenantId;
                }
            } catch (Exception e) {
                log.warn("从SaToken extra获取租户ID失败: {}", e.getMessage());
            }
        }

        log.warn("租户ID获取失败 - 动态租户为空, LoginHelper.getTenantId()也为空, SaToken extra也为空, 登录状态: {}", LoginHelper.isLogin());
        return null;
    }

    /**
     * 取当前请求的 SaToken 存储；无 Web/SaToken 上下文（定时任务、异步线程）时返回 null。
     */
    private static SaStorage currentStorage() {
        try {
            return SaHolder.getStorage();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 清除请求级租户号记忆化。
     *
     * <p>动态租户在同一请求内被 {@code setDynamic} / {@code clearDynamic} 改写后，
     * 记忆化结果就过期了，必须失效，否则后续查询会继续用旧租户号。</p>
     */
    private static void invalidateRequestTenant() {
        SaStorage storage = currentStorage();
        if (storage != null) {
            storage.delete(REQUEST_TENANT_KEY);
        }
    }

    /**
     * 取当前租户号，取不到时回落到配置的默认租户号。
     *
     * <p>20261017-chenweihua：{@link #getTenantId()} 在无登录态场景（开放接口、异步线程、
     * 定时任务）会返回 null。而 MyBatis-Plus 的租户拦截器在
     * {@code PlusTenantLineHandler.getTenantId()} 里就是用 {@code tenant.default-tenant-id}
     * 做同样的兜底 —— 应用自己显式给实体写 tenant_id 时若写成 null，
     * 就会和拦截器追加的条件不一致，结果是「写进去了、随后查不到」。</p>
     *
     * <p>读的是同一份配置项，不另立常量，避免多租户部署改环境变量时这里漏改。</p>
     */
    public static String getTenantIdOrDefault() {
        String tenantId = getTenantId();
        if (StringUtils.isNotBlank(tenantId)) {
            return tenantId;
        }
        String fallback = null;
        try {
            fallback = SpringUtils.getProperty("tenant.default-tenant-id", "000000");
        } catch (Exception e) {
            // 无 Spring 上下文（单测、异步线程、启动阶段）时 Hutool 的实现可能返回 null 或直接抛错。
            // 绝不能把 null 交给调用方拼进 SQL：tenant_id = NULL 恒不成立，会变成"数据写了查不到"。
            log.warn("[Tenant] 读取 tenant.default-tenant-id 失败，使用内置兜底 000000: {}", e.getMessage());
        }
        if (StringUtils.isBlank(fallback)) {
            fallback = "000000";
        }
        log.debug("[Tenant] 当前上下文无登录态，租户回落到默认租户: {}", fallback);
        return fallback;
    }

}

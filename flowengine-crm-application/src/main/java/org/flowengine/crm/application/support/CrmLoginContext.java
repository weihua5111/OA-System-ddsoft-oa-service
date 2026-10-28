package org.flowengine.crm.application.support;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;

import java.util.function.Supplier;

/**
 * CRM 登录上下文（用于把「谁发起的请求」透传到异步任务线程）。
 *
 * <p>20261026-chenweihua：数据权限靠 {@code LoginHelper} 取登录人，
 * 而 {@code LoginHelper} 读的是 Sa-Token 的线程本地存储 ——
 * 异步线程里没有登录态，{@code LoginHelper.getUserId()} 返回 null，
 * {@link CrmDataScopeResolver} 于是给一个恒不匹配的归属值，
 * **导出的文件会是空的**（而且没有任何报错，最难查的一类问题）。
 *
 * <p>所以异步任务必须在发起线程里把身份<b>捕获下来</b>，再装到异步线程里用：
 * <pre>{@code
 * CrmLoginContext context = CrmLoginContext.capture();      // 请求线程：拿身份
 * executor.execute(() -> context.runWith(() -> generate())); // 异步线程：带身份跑
 * }</pre>
 *
 * <p><b>不是绕过权限</b>：这里传递的是「发起人身份」，
 * 异步线程里算出来的数据范围与发起人在列表页看到的一致，
 * 权限判断照旧发生，只是发生在线程切换之前。
 */
@Slf4j
public final class CrmLoginContext {

    /** 当前线程上的登录上下文（异步线程里由 runWith 装上） */
    private static final ThreadLocal<CrmLoginContext> HOLDER = new ThreadLocal<>();

    /** 登录人 id */
    private final Long userId;

    /** 登录人部门 id */
    private final Long deptId;

    /** 是否超管 */
    private final boolean superAdmin;

    private CrmLoginContext(Long userId, Long deptId, boolean superAdmin) {
        this.userId = userId;
        this.deptId = deptId;
        this.superAdmin = superAdmin;
    }

    /**
     * 捕获当前登录上下文（必须在有登录态的线程里调用）。
     *
     * @return 捕获到的上下文；未登录时各字段为 null / false
     */
    public static CrmLoginContext capture() {
        Long userId = null;
        Long deptId = null;
        boolean superAdmin = false;
        try {
            userId = LoginHelper.getUserId();
        } catch (Exception e) {
            log.debug("[CMR·登录上下文] 取不到登录人 id");
        }
        try {
            deptId = LoginHelper.getDeptId();
        } catch (Exception e) {
            log.debug("[CMR·登录上下文] 取不到登录人部门 id");
        }
        try {
            superAdmin = LoginHelper.isSuperAdmin();
        } catch (Exception e) {
            log.debug("[CMR·登录上下文] 取不到超管标记");
        }
        return new CrmLoginContext(userId, deptId, superAdmin);
    }

    /** 当前线程的登录上下文；没有则返回 null */
    public static CrmLoginContext current() {
        return HOLDER.get();
    }

    /**
     * 在当前线程里带上登录上下文执行一段代码。
     *
     * @param context 要带的上下文
     * @param action  要执行的代码
     */
    public void runWith(Runnable action) {
        CrmLoginContext previous = HOLDER.get();
        HOLDER.set(this);
        try {
            action.run();
        } finally {
            // 还原而不是直接 remove：线程池会复用线程，残留的上下文会让下一个任务顶替上一个任务的身份
            if (previous == null) {
                HOLDER.remove();
            } else {
                HOLDER.set(previous);
            }
        }
    }

    /**
     * 在当前线程里带上登录上下文执行一段有返回值的代码。
     *
     * @param context 要带的上下文
     * @param action  要执行的代码
     * @return action 的返回值
     */
    public <T> T callWith(Supplier<T> action) {
        CrmLoginContext previous = HOLDER.get();
        HOLDER.set(this);
        try {
            return action.get();
        } finally {
            if (previous == null) {
                HOLDER.remove();
            } else {
                HOLDER.set(previous);
            }
        }
    }

    public Long getUserId() {
        return userId;
    }

    public Long getDeptId() {
        return deptId;
    }

    public boolean isSuperAdmin() {
        return superAdmin;
    }
}

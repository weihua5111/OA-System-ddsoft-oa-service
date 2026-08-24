package org.flowengine.common.mybatis.helper;

import java.util.function.Supplier;

/**
 * 数据权限助手类
 * 用于在特定场景下忽略数据权限过滤
 *
 * @author 陈伟华
 */
public class DataPermissionHelper {

    private static final ThreadLocal<Boolean> IGNORE_DATA_PERMISSION = ThreadLocal.withInitial(() -> false);

    private DataPermissionHelper() {
    }

    /**
     * 忽略数据权限执行
     * 在执行期间，当前的SQL不会进行数据权限过滤
     *
     * @param supplier 要执行的逻辑
     * @param <T>      返回值类型
     * @return 执行结果
     */
    public static <T> T ignore(Supplier<T> supplier) {
        try {
            IGNORE_DATA_PERMISSION.set(true);
            return supplier.get();
        } finally {
            IGNORE_DATA_PERMISSION.remove();
        }
    }

    /**
     * 忽略数据权限执行（无返回值）
     *
     * @param runnable 要执行的逻辑
     */
    public static void ignore(Runnable runnable) {
        try {
            IGNORE_DATA_PERMISSION.set(true);
            runnable.run();
        } finally {
            IGNORE_DATA_PERMISSION.remove();
        }
    }

    /**
     * 判断当前是否忽略数据权限
     *
     * @return true表示忽略数据权限
     */
    public static boolean isIgnore() {
        return IGNORE_DATA_PERMISSION.get();
    }
}

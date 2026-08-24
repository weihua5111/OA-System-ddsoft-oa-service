package org.flowengine.common.monitor.resilience;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.PageResult;

import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;

/**
 * 统一降级策略工厂
 * <p>
 * 为跨模块调用提供统一的超时处理和降级返回。
 * 当远程服务超时或异常时，按策略返回安全的降级值，保证主业务流程不中断。
 * <p>
 * 设计原则：
 * <ul>
 *   <li>静默降级：不抛出异常，只记录 WARN 日志</li>
 *   <li>安全默认值：空集合/null，保证调用方 NPE 安全</li>
 *   <li>可追溯：降级时打印模块名、操作名、异常原因</li>
 * </ul>
 *
 * @author 陈伟华
 * @see ResilienceExecutor
 */
@Slf4j
public final class ResilienceFallbackFactory {

    private ResilienceFallbackFactory() {
    }

    /**
     * 静态降级方法 - 返回空列表
     * <p>
     * 适用场景：列表查询类接口（panel/list/group/list 等）
     *
     * @param module    模块名称，如 "HomeAggregator"
     * @param operation 操作名称，如 "fetchGroupData"
     * @param e         触发的异常
     * @param <T>       列表元素类型
     * @return 空列表
     */
    public static <T> List<T> emptyListFallback(String module, String operation, Exception e) {
        log.warn("[降级] 模块[{}] 操作[{}] 触发降级，返回空列表，原因：{}",
                module, operation, e.getMessage());
        return Collections.emptyList();
    }

    /**
     * 静态降级方法 - 返回空分页结果
     * <p>
     * 适用场景：分页查询类接口
     *
     * @param module    模块名称
     * @param operation 操作名称
     * @param e         触发的异常
     * @param <T>       分页元素类型
     * @return 第1页空分页结果
     */
    public static <T> PageResult<T> emptyPageResultFallback(String module, String operation, Exception e) {
        log.warn("[降级] 模块[{}] 操作[{}] 触发降级，返回空分页，原因：{}",
                module, operation, e.getMessage());
        return PageResult.empty(1, 20);
    }

    /**
     * 静态降级方法 - 返回 null
     * <p>
     * 适用场景：单个对象查询类接口，调用方需自行判空
     *
     * @param module    模块名称
     * @param operation 操作名称
     * @param e         触发的异常
     * @param <T>       返回对象类型
     * @return null
     */
    public static <T> T nullFallback(String module, String operation, Exception e) {
        log.warn("[降级] 模块[{}] 操作[{}] 触发降级，返回null，原因：{}",
                module, operation, e.getMessage());
        return null;
    }

    /**
     * 静态降级方法 - 返回降级默认值
     * <p>
     * 适用场景：调用方自行指定降级值的情况
     *
     * @param module      模块名称
     * @param operation  操作名称
     * @param e          触发的异常
     * @param fallback   默认值
     * @param <T>        返回类型
     * @return 降级默认值
     */
    public static <T> T fallback(String module, String operation, Exception e, T fallback) {
        log.warn("[降级] 模块[{}] 操作[{}] 触发降级，返回默认值，原因：{}",
                module, operation, e.getMessage());
        return fallback;
    }

    /**
     * 创建带模块上下文的降级函数
     * <p>
     * 便捷工厂方法，减少调用方重复传入 module 参数。
     *
     * @param module 模块名称
     * @return 降级函数映射
     */
    public static FallbackContext forModule(String module) {
        return new FallbackContext(module);
    }

    /**
     * 降级上下文，绑定模块名后批量创建降级函数
     */
    public static class FallbackContext {
        private final String module;

        private FallbackContext(String module) {
            this.module = module;
        }

        public <T> List<T> emptyList(String operation, Exception e) {
            return emptyListFallback(module, operation, e);
        }

        public <T> PageResult<T> emptyPage(String operation, Exception e) {
            return emptyPageResultFallback(module, operation, e);
        }

        public <T> T nullValue(String operation, Exception e) {
            return nullFallback(module, operation, e);
        }

        public <T> T withFallback(String operation, Exception e, T fallback) {
            return fallback(module, operation, e, fallback);
        }
    }
}

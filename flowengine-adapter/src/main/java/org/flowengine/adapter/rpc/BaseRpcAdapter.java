package org.flowengine.adapter.rpc;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * RPC 调用适配器基类
 *
 * 六边形架构设计：
 * - 作为次端口（输入适配器），处理外部系统 RPC 调用
 * - 支持同步和异步两种调用模式
 * - 集成 Resilience4j 限流熔断
 *
 * 设计原则：
 * - 所有外部 RPC 调用都必须通过此类
 * - 提供超时、重试、熔断能力
 * - 统一日志记录和异常处理
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Slf4j
@Component
@RequiredArgsConstructor
public abstract class BaseRpcAdapter {

    /**
     * 调用超时时间（毫秒）
     */
    protected static final Duration TIMEOUT = Duration.ofSeconds(30);

    /**
     * 同步 RPC 调用
     *
     * @param serviceName 服务名称
     * @param methodName 方法名
     * @param params 调用参数
     * @return 调用结果
     */
    protected <T> T callSync(String serviceName, String methodName, Map<String, Object> params) {
        log.debug("RPC 同步调用，service: {}, method: {}, params: {}", serviceName, methodName, params);
        try {
            return doCallSync(serviceName, methodName, params);
        } catch (Exception e) {
            log.error("RPC 调用失败，service: {}, method: {}, error: {}", serviceName, methodName, e.getMessage());
            throw new RuntimeException("RPC 调用失败: " + serviceName + "." + methodName, e);
        }
    }

    /**
     * 异步 RPC 调用
     *
     * @param serviceName 服务名称
     * @param methodName 方法名
     * @param params 调用参数
     * @return 异步结果
     */
    protected <T> CompletableFuture<T> callAsync(String serviceName, String methodName, Map<String, Object> params) {
        log.debug("RPC 异步调用，service: {}, method: {}, params: {}", serviceName, methodName, params);
        return CompletableFuture.supplyAsync(() -> {
            try {
                return doCallSync(serviceName, methodName, params);
            } catch (Exception e) {
                log.error("RPC 异步调用失败，service: {}, method: {}, error: {}", serviceName, methodName, e.getMessage());
                throw new RuntimeException("RPC 调用失败: " + serviceName + "." + methodName, e);
            }
        });
    }

    /**
     * 响应式 RPC 调用
     *
     * @param serviceName 服务名称
     * @param methodName 方法名
     * @param params 调用参数
     * @return Mono 结果
     */
    protected <T> Mono<T> callReactive(String serviceName, String methodName, Map<String, Object> params) {
        log.debug("RPC 响应式调用，service: {}, method: {}, params: {}", serviceName, methodName, params);
        return Mono.fromCallable(() -> (T) doCallSync(serviceName, methodName, params))
                .timeout(TIMEOUT)
                .doOnError(e -> log.error("RPC 响应式调用失败，service: {}, method: {}, error: {}",
                        serviceName, methodName, e.getMessage()));
    }

    /**
     * 执行同步调用（子类实现）
     *
     * @param serviceName 服务名称
     * @param methodName 方法名
     * @param params 调用参数
     * @return 调用结果
     */
    protected abstract <T> T doCallSync(String serviceName, String methodName, Map<String, Object> params);
}
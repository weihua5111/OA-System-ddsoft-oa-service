package org.flowengine.adapter.rpc;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Map;

/**
 * HTTP RPC 适配器
 *
 * 六边形架构设计：
 * - 作为次端口（输出适配器），封装 HTTP 客户端调用
 * - 用于调用外部 REST API
 * - 集成到 BaseRpcAdapter 框架
 *
 * 设计原则：
 * - 使用 WebClient 进行响应式 HTTP 调用
 * - 支持 GET/POST/PUT/DELETE 方法
 * - 自动处理 JSON 序列化/反序列化
 * - 提供超时和重试机制
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Slf4j
@Component
public class HttpRpcAdapter extends BaseRpcAdapter {

    private final WebClient webClient;

    public HttpRpcAdapter(WebClient webClient) {
        this.webClient = webClient;
    }

    @Override
    @SuppressWarnings("unchecked")
    protected <T> T doCallSync(String serviceName, String methodName, Map<String, Object> params) {
        // 从 params 中提取 URL 和方法类型
        String url = (String) params.get("url");
        String httpMethod = (String) params.getOrDefault("method", "GET");
        Object body = params.get("body");
        Map<String, String> headers = (Map<String, String>) params.get("headers");

        log.debug("HTTP RPC 调用，URL: {}, Method: {}", url, httpMethod);

        org.springframework.http.HttpMethod method;
        try {
            method = org.springframework.http.HttpMethod.valueOf(httpMethod.toUpperCase());
        } catch (IllegalArgumentException e) {
            log.warn("Unknown HTTP method: {}, defaulting to GET", httpMethod);
            method = org.springframework.http.HttpMethod.GET;
        }

        WebClient.RequestBodySpec requestSpec = webClient.method(method)
                .uri(url);

        // 添加自定义头
        if (headers != null) {
            headers.forEach(requestSpec::header);
        }

        // 发送请求
        Object result;
        if (body != null) {
            result = requestSpec.bodyValue(body).retrieve().bodyToMono(Object.class).block(TIMEOUT);
        } else {
            result = requestSpec.retrieve().bodyToMono(Object.class).block(TIMEOUT);
        }

        log.debug("HTTP RPC 调用成功，URL: {}", url);
        return (T) result;
    }
}
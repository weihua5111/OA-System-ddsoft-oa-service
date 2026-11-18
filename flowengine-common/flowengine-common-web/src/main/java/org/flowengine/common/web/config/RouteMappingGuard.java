package org.flowengine.common.web.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.method.HandlerMethod;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 路由重复自检。
 *
 * <p>开发时间：2026-11-17　作者：chenweihua
 *
 * <p><b>要解决的问题</b>：同一个 {@code HTTP method + path} 被两个 Controller 声明时，
 * Spring 启动<b>不会</b>报错，运行期按注册顺序决定谁生效。结果是“接口能访问，但返回的不是
 * 想要的数据”，且本地/线上表现可能不一致，排查成本极高。
 *
 * <p><b>做法</b>：应用启动完成后遍历全部 {@link RequestMappingHandlerMapping}，
 * 按 {@code method + path} 聚合 handler，出现 2 个及以上即记为重复路由。
 *
 * <p><b>灰度策略（重要）</b>：默认只打 {@code ERROR} 日志，不阻断启动，
 * 避免存量路由问题把整个服务打挂。确认日志干净后，把配置
 * {@code flowengine.route-guard.strict=true} 打开，即可在启动阶段直接失败。
 *
 * <p><b>注意</b>：本类只读 {@code RequestMappingHandlerMapping} 的注册结果，
 * 不修改任何映射，也不引入额外依赖，对启动耗时的影响在毫秒级。
 */
@Slf4j
@Component
public class RouteMappingGuard implements ApplicationListener<ApplicationReadyEvent> {

    private static final String STRICT_PROPERTY = "flowengine.route-guard.strict";

    private final ObjectProvider<RequestMappingHandlerMapping> mappings;
    private final Environment environment;

    public RouteMappingGuard(ObjectProvider<RequestMappingHandlerMapping> mappings, Environment environment) {
        this.mappings = mappings;
        this.environment = environment;
    }

    /**
     * 把"除 path/method 之外还可能区分同一个 URL 的条件"拼成一段指纹。
     *
     * <p>Spring 允许同一 path+method 存在多个 handler，靠 {@code params/consumes/produces/headers}
     * 分流（如 BasicErrorController 的 errorHtml / error）。这些条件不同就不是重复路由。
     */
    private String conditionsOf(RequestMappingInfo info) {
        return "|params=" + info.getParamsCondition()
                + "|consumes=" + info.getConsumesCondition()
                + "|produces=" + info.getProducesCondition()
                + "|headers=" + info.getHeadersCondition();
    }

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        Map<String, List<String>> duplicates = new LinkedHashMap<>();

        mappings.orderedStream().forEach(mapping -> {
            Map<RequestMappingInfo, HandlerMethod> handlers = mapping.getHandlerMethods();
            handlers.forEach((info, handler) -> {
                Set<RequestMethod> verbs = info.getMethodsCondition().getMethods();
                // 类上未声明 method 的映射，按“任意方法”参与检查，避免漏判
                String[] methodNames = verbs.isEmpty()
                        ? new String[]{"ANY"}
                        : verbs.stream().map(Enum::name).sorted().toArray(String[]::new);
                for (String pattern : info.getPatternValues()) {
                    for (String methodName : methodNames) {
                        // 只有 path+method 一致、且 params/consumes/produces/headers 也一致才算真冲突。
                        // 否则会误报 Spring 自带的 BasicErrorController：errorHtml 限定 produces=text/html，
                        // error 不限，两者是按 Accept 分流，不是重复实现。
                        String key = methodName + " " + pattern + " " + conditionsOf(info);
                        duplicates.computeIfAbsent(key, k -> new ArrayList<>())
                                .add(handler.getBeanType().getSimpleName() + "#" + handler.getMethod().getName());
                    }
                }
            });
        });

        List<String> conflicts = new ArrayList<>();
        duplicates.forEach((key, owners) -> {
            if (owners.size() > 1) {
                conflicts.add(key + " -> " + owners);
            }
        });

        if (conflicts.isEmpty()) {
            log.info("[RouteMappingGuard] 路由自检通过，未发现重复的 method+path");
            return;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("[RouteMappingGuard] 发现 ").append(conflicts.size())
          .append(" 处重复路由（同一 method+path 被多个 Controller 声明）：\n");
        conflicts.forEach(c -> sb.append("  - ").append(c).append('\n'));

        if (environment.getProperty("flowengine.route-guard.strict", Boolean.class, Boolean.FALSE)) {
            sb.append("  flowengine.route-guard.strict=true，启动终止");
            throw new IllegalStateException(sb.toString());
        }
        sb.append("  当前为观察模式（strict 未开启），仅记录日志；确认无误后设置 ")
          .append(STRICT_PROPERTY).append("=true 以阻断启动");
        log.error(sb.toString());
    }
}

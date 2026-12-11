package org.flowengine.notice.application;

import cn.hutool.extra.spring.SpringUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.json.utils.JsonUtils;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

/**
 * 20261212-chenweihua
 * 纯单测引导（不改生产代码，hr HrJsonTestSupport 先例）：
 * JsonUtils 静态 OBJECT_MAPPER = SpringUtils.getBean(ObjectMapper.class)，无容器时类初始化即失败；
 * SseMessageUtils 静态块读 sse.enabled 并按需取 SseEmitterManager Bean，
 * 这里置 sse.enabled=false 让其跳过取 Bean——推送调用本身由 mockStatic 拦截记录。
 * 幂等：类初始化只发生一次，重复调用直接返回。
 */
public final class NoticePushTestSupport {

    private static boolean ready = false;

    private NoticePushTestSupport() {
    }

    public static synchronized void ensureInitialized() {
        if (ready) {
            return;
        }
        GenericApplicationContext ctx = new GenericApplicationContext();
        ctx.getEnvironment().getPropertySources().addFirst(
                new MapPropertySource("notice-test", Map.of("sse.enabled", "false")));
        ctx.refresh();
        // findAndRegisterModules 带上 JavaTimeModule：实体含 LocalDateTime，
        // 裸 ObjectMapper 序列化会抛异常，与生产 Boot 自动装配的口径对齐
        ctx.getBeanFactory().registerSingleton("objectMapper", new ObjectMapper().findAndRegisterModules());
        new SpringUtil().setApplicationContext(ctx);
        // 触发 JsonUtils 静态初始化（此刻 SpringUtil 已能按类型取出 ObjectMapper）
        JsonUtils.getObjectMapper();
        ready = true;
    }
}
package org.flowengine.hr.application.core.support;

import cn.hutool.extra.spring.SpringUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.json.utils.JsonUtils;
import org.springframework.context.support.GenericApplicationContext;

/**
 * 20261117-chenweihua：B0-T7 纯单测 JsonUtils 引导（不改生产代码）。
 * JsonUtils 的静态 OBJECT_MAPPER = SpringUtils.getBean(ObjectMapper.class)，无 Spring 容器时
 * 类初始化即失败。这里给 hutool SpringUtil 灌一个只含 ObjectMapper 单例的最小 GenericApplicationContext，
 * 再触发 JsonUtils 类初始化 —— 之后同 JVM 内所有用例可用真实 JSON 语义（非 mock 替身）。
 * 幂等：类初始化只发生一次，重复调用直接返回。
 */
public final class HrJsonTestSupport {

    private static boolean ready = false;

    private HrJsonTestSupport() {
    }

    public static synchronized void ensureInitialized() {
        if (ready) {
            return;
        }
        GenericApplicationContext ctx = new GenericApplicationContext();
        ctx.refresh();
        ctx.getBeanFactory().registerSingleton("objectMapper", new ObjectMapper());
        new SpringUtil().setApplicationContext(ctx);
        // 触发 JsonUtils 静态初始化（此刻 SpringUtil 已能按类型取出 ObjectMapper）
        JsonUtils.getObjectMapper();
        ready = true;
    }
}
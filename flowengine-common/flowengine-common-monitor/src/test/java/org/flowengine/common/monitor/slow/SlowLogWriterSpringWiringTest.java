package org.flowengine.common.monitor.slow;

import org.flowengine.common.monitor.AlertNotifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import javax.sql.DataSource;
import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;

/**
 * 20261219-chenweihua：验证告警通知器在真实 Spring 容器里确实被注入。
 *
 * <p>要回答的问题只有一个：{@code SlowLogWriter} 是 {@code SlowLogConfiguration} 用
 * {@code @Bean} 方法以 2 参构造创建的，它的 {@code @Autowired(required = false)} setter
 * 会不会被执行？如果不会，告警链路在生产上就是哑的（单测里是手工调 setter 验证的，
 * 证明不了容器行为）。这里起一个最小容器把这条装配路径跑一遍。
 */
@Tag("local")
class SlowLogWriterSpringWiringTest {

    @Test
    @DisplayName("容器对 @Bean 方法返回的实例同样执行 @Autowired 方法注入")
    void containerInjectsSetterOnBeanMethodInstance() throws Exception {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext()) {
            ctx.registerBean(DataSource.class, () -> mock(DataSource.class));
            ctx.registerBean(SlowLogProperties.class, SlowLogProperties::new);
            ctx.registerBean(AlertNotifier.class, () -> mock(AlertNotifier.class));
            // 与 SlowLogConfiguration#slowLogWriter 完全同形：@Bean 方法 + 2 参构造
            ctx.registerBean(SlowLogWriter.class, () -> new SlowLogWriter(
                    ctx.getBean(DataSource.class), ctx.getBean(SlowLogProperties.class)));
            ctx.refresh();

            SlowLogWriter writer = ctx.getBean(SlowLogWriter.class);
            Field field = SlowLogWriter.class.getDeclaredField("alertNotifierProvider");
            field.setAccessible(true);
            assertNotNull(field.get(writer), "AlertNotifier 的 ObjectProvider 应当被注入");
        }
    }
}

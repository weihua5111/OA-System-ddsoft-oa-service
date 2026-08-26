package org.flowengine;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 慢 Bean 探针。
 *
 * <p>通过 BeanPostProcessor 记录每个 Bean 的初始化耗时，
 * 超过 {@value #THRESHOLD_MS} 毫秒的逐个打印，
 * 用于定位启动"静默空白段"具体卡在哪个服务(如 SnailJob 客户端、Flowable 引擎等)。
 * 快速 Bean 不打印，避免上千个 Bean 刷屏。
 *
 * @author 陈伟华
 */
public class SlowBeanProbe implements BeanPostProcessor {

    /** 超过该耗时(毫秒)才打印 */
    private static final long THRESHOLD_MS = 1000L;

    private static final String YELLOW = "\033[33m";
    private static final String RESET = "\033[0m";

    private final Map<String, Long> startTimes = new ConcurrentHashMap<>();

    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) throws BeansException {
        startTimes.put(beanName, System.nanoTime());
        return bean;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        Long start = startTimes.remove(beanName);
        if (start != null) {
            double ms = (System.nanoTime() - start) / 1_000_000.0;
            if (ms >= THRESHOLD_MS) {
                System.out.println(YELLOW + String.format("  ⏱ Bean 初始化耗时 %6.1fs: %s", ms / 1000.0, beanName) + RESET);
            }
        }
        return bean;
    }
}

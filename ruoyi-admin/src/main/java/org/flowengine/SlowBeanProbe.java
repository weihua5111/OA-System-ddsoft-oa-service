package org.flowengine;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;

/**
 * 慢 Bean 探针 + Bean 初始化进度条。
 *
 * <p>通过 BeanPostProcessor 在容器刷新(initialize Bean)阶段做两件事：
 * <ol>
 *   <li>进度条：统计"已初始化 Bean 数 / 总 Bean 数"，按时间节流打印百分比与当前正在初始化的 Bean 名，
 *       消除 {@link StartupProgressListener} 大阶段之间"开始刷新容器 → 容器刷新完成"这段长达数十秒的静默空白。</li>
 *   <li>慢点打点：单个 Bean 初始化超过 {@value #THRESHOLD_MS} 毫秒的单独打印，定位卡在哪个服务
 *       (如 SnailJob 客户端、Flowable 引擎等)。</li>
 * </ol>
 *
 * <p>总 Bean 数在构造时拿到的 {@link ConfigurableListableBeanFactory} 上<strong>惰性读取</strong>
 * (首個 Bean 后处理回调时再读，此时 Bean 定义已加载完毕，避免 ApplicationContextInitializer 阶段
 * 定义尚未注册导致拿到 0)。分母为自适应值：若实际初始化数超过定义数(例如 FactoryBean 产物、内部 Bean)，
 * 以较大者为准，保证进度条最终能走到 100%。
 *
 * @author 陈伟华
 */
public class SlowBeanProbe implements BeanPostProcessor {

    /** 超过该耗时(毫秒)才单独打印慢 Bean */
    private static final long THRESHOLD_MS = 1000L;
    /** 进度条刷新最小间隔(毫秒)，避免上千个 Bean 刷屏 */
    private static final long PRINT_INTERVAL_MS = 1500L;
    /** 进度条宽度 */
    private static final int BAR_WIDTH = 20;

    private static final String YELLOW = "\033[33m";
    private static final String CYAN = "\033[36m";
    private static final String GREEN = "\033[32m";
    private static final String RESET = "\033[0m";

    private final ConfigurableListableBeanFactory beanFactory;

    private final java.util.Map<String, Long> startTimes = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.atomic.AtomicInteger initialized = new java.util.concurrent.atomic.AtomicInteger(0);

    private volatile int totalBeans = -1;
    private volatile long refreshStartMs = -1;
    private volatile long lastPrintMs = 0;
    private volatile String lastBean = "";
    private volatile boolean finalized = false;

    public SlowBeanProbe(ConfigurableListableBeanFactory beanFactory) {
        this.beanFactory = beanFactory;
    }

    /** 惰性读取总 Bean 数(首個回调时 Bean 定义已加载) */
    private int totalBeans() {
        if (totalBeans < 0) {
            try {
                totalBeans = beanFactory.getBeanDefinitionCount();
            } catch (Exception ignore) {
                totalBeans = 0;
            }
        }
        return totalBeans;
    }

    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) throws BeansException {
        if (refreshStartMs < 0) {
            refreshStartMs = System.currentTimeMillis();
        }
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

        int done = initialized.incrementAndGet();
        lastBean = beanName;
        printProgress(done);
        return bean;
    }

    private void printProgress(int done) {
        int total0 = totalBeans();
        if (total0 <= 0) {
            return;
        }
        // 自适应分母：实际初始化数可能超过定义数(FactoryBean 产物/内部 Bean)，保证最终走到 100%
        int total = Math.max(total0, done);

        long now = System.currentTimeMillis();
        boolean first = (done == 1);
        boolean reachedEnd = (done >= total0);
        boolean intervalElapsed = (now - lastPrintMs) >= PRINT_INTERVAL_MS;

        // 收尾行：首次、触达定义总数、或达到刷新间隔时打印；收尾只打一次
        boolean shouldPrint = first || reachedEnd || intervalElapsed;
        if (reachedEnd) {
            if (finalized) {
                shouldPrint = false;
            } else {
                finalized = true;
            }
        }
        if (!shouldPrint) {
            return;
        }
        lastPrintMs = now;

        int pct = (int) Math.min(100, Math.round(done * 100.0 / total));
        int filled = (int) Math.round(pct / 100.0 * BAR_WIDTH);
        StringBuilder bar = new StringBuilder("[");
        for (int i = 0; i < BAR_WIDTH; i++) {
            bar.append(i < filled ? '=' : ' ');
        }
        bar.append("]");

        double elapsed = refreshStartMs > 0 ? (now - refreshStartMs) / 1000.0 : 0;
        String tail = reachedEnd ? (GREEN + " ✓ 完成" + RESET) : "";
        System.out.println(CYAN + String.format(
                "[Bean初始化 %s %3d%% | %5d/%5d | 已用 %.1fs] 当前: %s%s",
                bar, pct, done, total0, elapsed, lastBean, tail) + RESET);
    }
}

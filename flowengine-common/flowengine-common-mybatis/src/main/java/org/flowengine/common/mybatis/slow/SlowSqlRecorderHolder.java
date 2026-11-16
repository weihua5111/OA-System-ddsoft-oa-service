package org.flowengine.common.mybatis.slow;

/**
 * 慢 SQL 采集实现的静态注册点。
 *
 * <p>20261117-chenweihua：拦截器由 MybatisPlusConfig 直接 new 出来挂到插件链上（不是 Spring Bean），
 * 因此用静态持有者把"上层实现"传进来；实现方（monitor）在 @PostConstruct 注册、@PreDestroy 注销。
 * volatile 保证注册结果对工作线程立即可见。
 */
public final class SlowSqlRecorderHolder {

    private static volatile SlowSqlRecorder recorder;

    private SlowSqlRecorderHolder() {
    }

    public static void register(SlowSqlRecorder value) {
        recorder = value;
    }

    public static void unregister() {
        recorder = null;
    }

    public static SlowSqlRecorder get() {
        return recorder;
    }
}

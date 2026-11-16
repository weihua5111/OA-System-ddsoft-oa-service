package org.flowengine.common.mybatis.slow;

/**
 * 慢 SQL 采集桥梁。
 *
 * <p>20261117-chenweihua：MyBatis 层不反向依赖监控模块（否则 common-mybatis → common-monitor
 * 会与 monitor 对 mybatis 的依赖形成环）。这里只留一个接口 + 静态注册点，
 * 由上层（flowengine-common-monitor）在启动时注册实现，未注册时拦截器整条链路短路。
 *
 * <p><b>未注册即零成本</b>：拦截器在 {@link SlowSqlRecorderHolder#get()} 返回 null 时直接放行，
 * 不做计时——关闭慢日志功能时，业务 SQL 不多付一次 nanoTime。
 */
public interface SlowSqlRecorder {

    /** 是否启用（配置可运行时关闭，避免为每一跳 SQL 付采集成本） */
    default boolean enabled() {
        return true;
    }

    /** 记录一次 SQL 执行（无论快慢都会回调，调用方据此累计请求级 SQL 条数/总耗时） */
    void record(SqlTrace trace);
}

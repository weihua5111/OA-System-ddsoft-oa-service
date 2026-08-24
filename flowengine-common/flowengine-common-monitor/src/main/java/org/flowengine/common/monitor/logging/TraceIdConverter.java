package org.flowengine.common.monitor.logging;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.pattern.CompositeConverter;

/**
 * FlowEngine 简化的 traceId 日志转换器
 * <p>
 * 用于 logback 配置中，从 MDC 获取 traceId 并添加到日志输出。
 * <p>
 * 使用方式（在 logback-spring.xml 中）：
 * <pre>
 * &lt;conversionRule conversionWord="traceId"
 *     converterClass="org.flowengine.common.monitor.logging.TraceIdConverter" /&gt;
 * &lt;pattern&gt;[%traceId] %d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n&lt;/pattern&gt;
 * </pre>
 *
 * @author 陈伟华
 * @since 2026-04-14
 */
public class TraceIdConverter extends CompositeConverter<ILoggingEvent> {

    @Override
    protected String transform(ILoggingEvent event, String in) {
        Object traceId = event.getMDCPropertyMap().get("traceId");
        if (traceId != null && !traceId.toString().isBlank()) {
            return traceId.toString();
        }
        return "-";
    }
}
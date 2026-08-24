package org.flowengine.common.monitor;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.flowengine.common.config.SlowQueryProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

/**
 * 慢查询监控切面
 *
 * <p>基于AOP拦截标记了 @SlowQueryMonitor 注解的方法，记录执行时间。
 * 当执行时间超过阈值时，根据级别输出不同日志：
 * <ul>
 *   <li>注意级：> noticeThreshold（WARN 级别）</li>
 *   <li>警告级：> warningThreshold（WARN 级别 + 特殊标记）</li>
 *   <li>严重级：> criticalThreshold（ERROR 级别 + 触发告警通知）</li>
 *   <li>极严重级：> extremeThreshold（ERROR 级别 + 触发紧急告警通知）</li>
 * </ul>
 *
 * @author 陈伟华
 * @see SlowQueryMonitor
 * @see SlowQueryProperties
 */
@Slf4j
@Aspect
@Component
@Order(2)
public class SlowQueryAspect {

    private final SlowQueryProperties properties;
    private final AlertNotifier alertNotifier;

    @Autowired
    public SlowQueryAspect(SlowQueryProperties properties,
                          @Autowired(required = false) AlertNotifier alertNotifier) {
        this.properties = properties;
        this.alertNotifier = alertNotifier;
    }

    @Around("@annotation(slowQueryMonitor)")
    public Object around(ProceedingJoinPoint point, SlowQueryMonitor slowQueryMonitor) throws Throwable {
        if (!properties.isEnabled()) {
            return point.proceed();
        }

        MethodSignature signature = (MethodSignature) point.getSignature();
        Method method = signature.getMethod();
        SlowQueryMonitor monitor = method.getAnnotation(SlowQueryMonitor.class);

        // 获取注解中的阈值配置
        long noticeThreshold = monitor.noticeThreshold();
        long warningThreshold = monitor.warningThreshold();
        long criticalThreshold = monitor.criticalThreshold();
        long extremeThreshold = monitor.extremeThreshold();

        long startTime = System.nanoTime();
        Object result = null;
        Throwable thrown = null;

        try {
            return point.proceed();
        } catch (Throwable t) {
            thrown = t;
            throw t;
        } finally {
            long executionTimeNanos = System.nanoTime() - startTime;
            long executionTimeMs = executionTimeNanos / 1_000_000;

            if (executionTimeMs > noticeThreshold) {
                AlertLevel level = calculateLevel(executionTimeMs, noticeThreshold, warningThreshold, criticalThreshold, extremeThreshold);
                String description = resolveDescription(monitor.description(), method);
                String argsSummary = monitor.logDetails() ? getArgsSummary(point.getArgs()) : "N/A";

                logSlowQuery(level, signature, executionTimeMs, noticeThreshold, warningThreshold, criticalThreshold, extremeThreshold,
                        description, argsSummary);

                // 严重级别触发告警通知
                if (level == AlertLevel.CRITICAL && properties.isAlertEnabled() && alertNotifier != null) {
                    alertNotifier.sendAlert(AlertNotification.builder()
                            .methodName(signature.getName())
                            .className(signature.getDeclaringTypeName())
                            .executionTimeMs(executionTimeMs)
                            .thresholdMs(criticalThreshold)
                            .level(level)
                            .description(description)
                            .build());
                }

                // 极严重级别触发紧急告警通知
                if (level == AlertLevel.EXTREME && properties.isAlertEnabled() && alertNotifier != null) {
                    alertNotifier.sendAlert(AlertNotification.builder()
                            .methodName(signature.getName())
                            .className(signature.getDeclaringTypeName())
                            .executionTimeMs(executionTimeMs)
                            .thresholdMs(extremeThreshold)
                            .level(level)
                            .description("[紧急] " + description)
                            .build());
                }
            }
        }
    }

    /**
     * 计算告警级别
     */
    private AlertLevel calculateLevel(long executionTime, long noticeThreshold,
                                     long warningThreshold, long criticalThreshold, long extremeThreshold) {
        if (executionTime > extremeThreshold) {
            return AlertLevel.EXTREME;
        } else if (executionTime > criticalThreshold) {
            return AlertLevel.CRITICAL;
        } else if (executionTime > warningThreshold) {
            return AlertLevel.WARNING;
        } else {
            return AlertLevel.NOTICE;
        }
    }

    private String resolveDescription(String description, Method method) {
        if (description != null && !description.isBlank()) {
            return description;
        }
        return method.getDeclaringClass().getSimpleName() + "." + method.getName();
    }

    private void logSlowQuery(AlertLevel level, MethodSignature signature,
                             long executionTime, long noticeThreshold, long warningThreshold,
                             long criticalThreshold, long extremeThreshold,
                             String description, String argsSummary) {
        String className = signature.getDeclaringTypeName();
        String methodName = signature.getName();

        switch (level) {
            case EXTREME -> log.error("[慢查询-极严重] {} | 执行时间: {}ms | 阈值: {}ms | 描述: {} | 方法: {}.{} | 参数: {}",
                    level.getEmoji(), executionTime, extremeThreshold, description,
                    className, methodName, argsSummary);
            case CRITICAL -> log.error("[慢查询-严重] {} | 执行时间: {}ms | 阈值: {}ms | 描述: {} | 方法: {}.{} | 参数: {}",
                    level.getEmoji(), executionTime, criticalThreshold, description,
                    className, methodName, argsSummary);
            case WARNING -> log.warn("[慢查询-警告] {} | 执行时间: {}ms | 阈值: {}ms | 描述: {} | 方法: {}.{} | 参数: {}",
                    level.getEmoji(), executionTime, warningThreshold, description,
                    className, methodName, argsSummary);
            default -> log.warn("[慢查询-注意] {} | 执行时间: {}ms | 阈值: {}ms | 描述: {} | 方法: {}.{} | 参数: {}",
                    level.getEmoji(), executionTime, noticeThreshold, description,
                    className, methodName, argsSummary);
        }
    }

    private String getArgsSummary(Object[] args) {
        if (args == null || args.length == 0) {
            return "none";
        }

        StringBuilder sb = new StringBuilder();
        int maxParams = Math.min(args.length, 3);

        for (int i = 0; i < maxParams; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            Object arg = args[i];
            if (arg == null) {
                sb.append("null");
            } else if (arg instanceof String) {
                String str = (String) arg;
                sb.append(str.length() > 20 ? "\"" + str.substring(0, 20) + "...\"" : "\"" + str + "\"");
            } else if (arg instanceof Long || arg instanceof Integer || arg instanceof Double) {
                sb.append(arg);
            } else if (arg.getClass().isArray()) {
                sb.append(arg.getClass().getComponentType().getSimpleName()).append("[]");
            } else {
                String str = arg.toString();
                sb.append(str.length() > 20 ? str.substring(0, 20) + "..." : str);
            }
        }

        if (args.length > 3) {
            sb.append(" ...(").append(args.length).append(" params)");
        }

        return sb.toString();
    }

    /**
     * 告警级别枚举
     * <p>按严重程度递增: NOTICE -> WARNING -> CRITICAL -> EXTREME
     */
    public enum AlertLevel {
        NOTICE("\u26A0\uFE0F"),   // ⚠️ 注意
        WARNING("\uD83D\uDEA8"),    // 🚨 警告
        CRITICAL("\uD83D\uDED1"),  // 🛑 严重
        EXTREME("\uD83D\uDD25");   // 🔥 极严重

        private final String emoji;

        AlertLevel(String emoji) {
            this.emoji = emoji;
        }

        public String getEmoji() {
            return emoji;
        }
    }
}

package org.flowengine.common.ratelimit;

import java.lang.annotation.*;

/**
 * 分级限流注解
 * 
 * <p>用于方法级别限流控制，支持5个优先级等级：
 * <ul>
 *   <li>{@link Priority#P0} - 极高优先级：200次/秒，核心交易场景</li>
 *   <li>{@link Priority#P1} - 高优先级：100次/秒，用户操作场景</li>
 *   <li>{@link Priority#P2} - 普通优先级：50次/秒，查询操作场景（默认）</li>
 *   <li>{@link Priority#P3} - 低优先级：20次/秒，统计报表场景</li>
 *   <li>{@link Priority#P4} - 极低优先级：10次/秒，后台任务场景</li>
 * </ul>
 * 
 * <p>使用示例：
 * <pre>
 * // 默认P2普通优先级
 * {@code @RateLimit}
 * public PageResult<Article> list(ArticleQueryDTO query) { ... }
 * 
 * // P0极高优先级 - 支付场景
 * {@code @RateLimit(priority = RateLimit.Priority.P0, message = "支付请求过于频繁")}
 * public void pay(PayDTO payDTO) { ... }
 * 
 * // P1高优先级 - 评论场景
 * {@code @RateLimit(priority = RateLimit.Priority.P1, message = "评论过于频繁")}
 * public void comment(CommentDTO comment) { ... }
 * 
 * // P3低优先级 - 导出场景
 * {@code @RateLimit(priority = RateLimit.Priority.P3, message = "导出任务较多，请稍后再试")}
 * public void export(ExportDTO export) { ... }
 * </pre>
 * 
 * @author 陈伟华
 * @since 2026-04-03
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimit {
    
    /**
     * 优先级等级，默认P2普通优先级
     */
    Priority priority() default Priority.P2;
    
    /**
     * 自定义QPS（覆盖优先级默认值）
     * <p>当值大于0时，优先使用此值创建动态限流器
     */
    double qps() default -1;
    
    /**
     * 限流触发时的错误提示消息
     */
    String message() default "请求过于频繁，请稍后再试";
    
    /**
     * 优先级枚举
     * 
     * @author 陈伟华
     */
    enum Priority {
        /** 极高优先级：200次/秒，核心交易（支付、下单、充值） */
        P0,
        
        /** 高优先级：100次/秒，用户操作（评论、点赞、发帖） */
        P1,
        
        /** 普通优先级：50次/秒，查询操作（列表、详情） */
        P2,
        
        /** 低优先级：20次/秒，统计报表（报表生成、数据导出） */
        P3,
        
        /** 极低优先级：10次/秒，后台任务（日志处理、缓存刷新） */
        P4
    }
}

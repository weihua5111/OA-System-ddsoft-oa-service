package org.flowengine.common.ratelimit;

/**
 * 分级限流常量定义
 * 
 * <p>按照业务优先级分为五个等级：
 * <ul>
 *   <li>P0 - 极高优先级：核心交易、支付、下单</li>
 *   <li>P1 - 高优先级：用户操作、评论、点赞</li>
 *   <li>P2 - 普通优先级：查询操作</li>
 *   <li>P3 - 低优先级：统计、报表</li>
 *   <li>P4 - 极低优先级：日志、缓存刷新</li>
 * </ul>
 * 
 * @author 陈伟华
 * @since 2026-04-03
 */
public final class RateLimitConstants {
    
    private RateLimitConstants() {}
    
    // ========== 每秒请求数限制 ==========
    
    /**
     * P0 极高优先级（核心交易）
     * <p>限制：200次/秒
     * <p>场景：支付、下单、充值
     */
    public static final int P0_REQUESTS_PER_SECOND = 200;

    /**
     * P1 高优先级（用户操作）
     * <p>限制：100次/秒
     * <p>场景：评论、点赞、发帖
     */
    public static final int P1_REQUESTS_PER_SECOND = 100;

    /**
     * P2 普通优先级（查询操作）
     * <p>限制：50次/秒
     * <p>场景：列表查询、详情查询
     */
    public static final int P2_REQUESTS_PER_SECOND = 50;

    /**
     * P3 低优先级（统计报表）
     * <p>限制：20次/秒
     * <p>场景：报表生成、数据导出
     */
    public static final int P3_REQUESTS_PER_SECOND = 20;

    /**
     * P4 极低优先级（后台任务）
     * <p>限制：10次/秒
     * <p>场景：日志处理、缓存刷新
     */
    public static final int P4_REQUESTS_PER_SECOND = 10;
    
    // ========== 每分钟请求数限制 ==========
    
    public static final long P0_REQUESTS_PER_MINUTE = 5000L;
    public static final long P1_REQUESTS_PER_MINUTE = 3000L;
    public static final long P2_REQUESTS_PER_MINUTE = 1000L;
    public static final long P3_REQUESTS_PER_MINUTE = 200L;
    public static final long P4_REQUESTS_PER_MINUTE = 50L;
    
    // ========== 限流器名称 ==========
    
    public static final String RATE_LIMITER_P0 = "rateLimiterP0";
    public static final String RATE_LIMITER_P1 = "rateLimiterP1";
    public static final String RATE_LIMITER_P2 = "rateLimiterP2";
    public static final String RATE_LIMITER_P3 = "rateLimiterP3";
    public static final String RATE_LIMITER_P4 = "rateLimiterP4";
    
    // ========== 默认超时时间(毫秒) ==========
    
    public static final long DEFAULT_TIMEOUT_MS = 500L;
}

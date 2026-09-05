package org.flowengine.workflow.application.workflow.annotation;

import java.lang.annotation.*;

/**
 * CQRS 查询服务标记注解
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 说明：标记此注解的服务遵循 CQRS（Command Query Responsibility Segregation）架构模式，
 *       允许查询服务直接依赖 infrastructure 层的 Mapper 进行数据访问。
 *       这些服务通常涉及复杂的跨表查询、聚合统计等操作，不适合简单的 Repository 端口抽象。
 * 
 * 使用场景：
 * - 统计类服务（如 ProcessInstanceStatisticsService）
 * - 复杂查询服务（如 ProcessInstanceQueryService）
 * - 跨域搜索服务（如 GlobalSearchApplicationService）
 * 
 * 架构意义：
 * - 在 DDD 分层架构中，应用层通常应依赖 domain 的 Repository 端口
 * - 但对于复杂的查询场景，强行套用 Repository 端口会导致过度抽象
 * - CQRS 模式下，查询侧直接用 Mapper 读数据是合理的业界实践
 * - 此注解用于明确标识这类特殊的服务，在架构测试中给予豁免
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CQRSQueryService {
    /**
     * 豁免原因说明
     * 
     * @return 描述为什么该服务需要 CQRS 模式
     */
    String reason() default "";
}

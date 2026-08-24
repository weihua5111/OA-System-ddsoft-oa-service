package org.flowengine.domain;

/**
 * FlowEngine Domain 层应用入口（测试标记类）
 *
 * <p>本类仅用于 ArchUnit 架构测试的包扫描标识，不包含任何业务逻辑。
 * 由于 flowengine-domain 是纯领域层模块（DDD），不包含 Spring Boot 入口，
 * 因此创建此标记类用于 ArchUnit 识别需要扫描的包范围。
 *
 * <p>模块说明：
 * <ul>
 *   <li>flowengine-domain：DDD 领域层，包含聚合根、实体、值对象、仓储接口、领域服务</li>
 *   <li>遵循六边形架构（Hexagonal Architecture）设计</li>
 *   <li>不依赖任何基础设施层（Infrastructure）</li>
 *   <li>是整个系统的核心层，不应有外部依赖</li>
 * </ul>
 *
 * @author ChenWeihua
 * @date 2026-04-09
 * @see DomainArchitectureTest
 * @see DependencyRuleTest
 * @see DomainModelArchitectureTest
 * @see PackageStructureTest
 */
public final class FlowEngineDomainApplication {

    private FlowEngineDomainApplication() {
        throw new UnsupportedOperationException("This is a marker class and should not be instantiated");
    }
}
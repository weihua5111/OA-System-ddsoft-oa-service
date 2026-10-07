package org.flowengine.reservation.domain.gateway;

import org.flowengine.reservation.domain.valueobject.DispatchRuleProfile;
import org.flowengine.reservation.domain.valueobject.ServiceBookingProfile;

/**
 * 服务配置查询端口（运行域 → 配置域）。
 * 20261007-chenweihua：运行域只能通过本端口拿到服务的可约性与流程配置，
 * 不得直接读 fe_rsv_service / fe_rsv_service_rule 等配置域表。
 *
 * <p><b>为什么要划这条边界</b>：配置域的表结构会随后台配置项持续演进（本轮就多出了
 * 门户、SLA、资产、知识库等一堆表）。运行域若直接读表，配置域每加一个字段都要回头改运行域，
 * 且「服务已下线」这类状态判断会在两边各写一遍，迟早出现一处判了一处没判。
 *
 * <p>正式实现由 P2（A2）基于 {@code ServiceRuntimeConfigAssembler} 提供；
 * 在 P2 交付前由基础设施层的本地兜底实现顶上，A2 的 Bean 一旦注册即自动接管。
 */
public interface ServiceConfigGateway {

    /**
     * 读取服务的可约性与流程配置。
     *
     * @param serviceId 服务主键
     * @return 服务档案；服务不存在或已下线时返回 null，由调用方决定是否拒绝下单
     */
    ServiceBookingProfile load(Long serviceId);

    /**
     * 读取服务的派单规则。
     *
     * @param serviceId 服务主键
     * @return 派单规则；未配置时返回 {@link DispatchRuleProfile#none()}
     */
    DispatchRuleProfile loadDispatchRule(Long serviceId);
}

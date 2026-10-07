package org.flowengine.reservation.domain.gateway;

import org.flowengine.reservation.domain.valueobject.ResourceCandidate;

import java.util.List;

/**
 * 受约资源查询端口（运行域 → 配置域）。
 * 20261007-chenweihua：派单需要「这个服务下有哪些可派的人/物、各自忙不忙、有没有对应技能」，
 * 这些信息全部在配置域（fe_rsv_resource / fe_rsv_resource_tag / fe_rsv_resource_leave）。
 *
 * <p>在途单量（inFlightCount）要由运行域的订单数据算，所以本端口只提供主数据与标签，
 * 负载由 {@code DispatchEngine} 用运行域自己的统计补齐——避免配置域反过来依赖运行域。
 */
public interface ResourceQueryGateway {

    /**
     * 列出服务下可用于派单的资源。
     *
     * @param serviceId 服务主键
     * @return 候选资源；无资源时返回空列表（调用方据此进抢单池或转人工）
     */
    List<ResourceCandidate> listCandidates(Long serviceId);

    /**
     * 判断资源在给定时间窗内是否可派（排休与停诊）。
     *
     * @param resourceId 资源主键
     * @param startTime  服务开始时间
     * @param endTime    服务结束时间
     * @return true=时间窗内可用
     */
    boolean isAvailable(Long resourceId, java.time.LocalDateTime startTime, java.time.LocalDateTime endTime);
}

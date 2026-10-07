package org.flowengine.reservation.infrastructure.gateway;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.reservation.domain.gateway.ResourceQueryGateway;
import org.flowengine.reservation.domain.repository.FeRsvResourceLeaveRepository;
import org.flowengine.reservation.domain.valueobject.ResourceCandidate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 受约资源查询端口的默认实现。
 * 20261007-chenweihua：配置域尚未提供「服务下可派资源 + 标签」的查询端口
 * （fe_rsv_resource / fe_rsv_resource_tag 的仓储仍归 A2），
 * 因此候选集暂返回空，自动派单会走「无人可派 → 进抢单池或转人工」这条既有的兜底路径。
 *
 * <p><b>为什么返回空而不是抛异常</b>：自动派单失败不是错误状态，规则链本身就定义了
 * 兜底分支。抛异常会让「A2 未交付」升级成「下单不可用」，把配置域的进度问题变成运行域故障。
 *
 * <p><b>为什么排休判定是真的</b>：排休查询（fe_rsv_resource_leave）已有仓储接口可用，
 * 且「派给正在休假的人」是必须避免的硬错误，所以这一项不留空实现。
 *
 * <p>A2 提供资源查询端口后本 Bean 自动让位。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnMissingBean(ResourceQueryGateway.class)
public class DefaultResourceQueryGateway implements ResourceQueryGateway {

    private final FeRsvResourceLeaveRepository leaveRepository;

    @Override
    public List<ResourceCandidate> listCandidates(Long serviceId) {
        log.warn("配置域资源查询端口未就绪，服务 {} 的自动派单候选集为空，将转人工或抢单池", serviceId);
        return List.of();
    }

    @Override
    public boolean isAvailable(Long resourceId, LocalDateTime startTime, LocalDateTime endTime) {
        if (resourceId == null) {
            return false;
        }
        if (startTime == null || endTime == null) {
            // 无时间窗信息时不做排休判断（如按号源预约不指定具体时刻），
            // 返回 true 让后续的负载与标签判断继续生效
            return true;
        }
        return leaveRepository.listApprovedOverlapping(resourceId, startTime, endTime).isEmpty();
    }
}

package org.flowengine.reservation.application.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.reservation.domain.gateway.ResourceQueryGateway;
import org.flowengine.reservation.domain.valueobject.ResourceCandidate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 受约人姓名解析。
 * 20261007-chenweihua：订单与待办上都有一列「受约人姓名快照」，用于列表与详情直接展示，
 * 不必每次回配置域关联查询。原实现把 {@code userId} 的字符串直接写进这一列，
 * 于是前端「受约人」一栏显示成 {@code 10086} 这样的数字——看起来像姓名，其实是 ID，
 * 且事后无法区分「没查到姓名」与「姓名真的叫 10086」。
 *
 * <p>本类只做一件事：拿 userId 去资源主数据（{@code fe_rsv_resource}）换姓名。
 * 查不到就返回 null——<b>绝不回落成 ID</b>，宁可显示空白，
 * 让「资源主数据没维护姓名」这个配置问题暴露出来，而不是被一个数字掩盖。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProviderNameSupport {

    private final ResourceQueryGateway resourceQueryGateway;

    /**
     * 解析受约人姓名。
     *
     * @param serviceId  服务主键，用于定位资源池
     * @param resourceId 资源主键，可为空
     * @param userId     受约人用户主键，可为空
     * @return 姓名；无法解析返回 null
     */
    public String resolve(Long serviceId, Long resourceId, Long userId) {
        if (serviceId == null || (resourceId == null && userId == null)) {
            return null;
        }
        List<ResourceCandidate> candidates;
        try {
            candidates = resourceQueryGateway.listCandidates(serviceId);
        } catch (Exception e) {
            // 配置域不可用不应让派单失败：姓名只是展示信息，派单本身必须落地
            log.warn("解析受约人姓名失败 serviceId={} 原因={}", serviceId, e.getMessage());
            return null;
        }
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        for (ResourceCandidate candidate : candidates) {
            if (!matches(candidate, resourceId, userId)) {
                continue;
            }
            if (candidate.getResourceName() != null && !candidate.getResourceName().isBlank()) {
                return candidate.getResourceName();
            }
        }
        return null;
    }

    private boolean matches(ResourceCandidate candidate, Long resourceId, Long userId) {
        // 优先按资源主键匹配：资源可能不是人（会议室），此时 userId 为空
        if (resourceId != null && resourceId.equals(candidate.getResourceId())) {
            return true;
        }
        return userId != null && userId.equals(candidate.getUserId());
    }
}

package org.flowengine.reservation.application.gateway;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.reservation.domain.gateway.CredentialGateway;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

/**
 * 凭证网关的本地默认实现（占位）。
 * 20261007-chenweihua：凭证的三个动作由 P5（A5）实现，运行域只表达意图。
 *
 * <p><b>为什么必须有这个类</b>：{@code OrderApplicationService} 用构造器强注入
 * {@link CredentialGateway}，而 P5 的真实实现（接 {@code fe_rsv_credential} 仓储）在集成前
 * 不存在于本仓。全仓 0 个 {@code implements CredentialGateway}，
 * 意味着 Spring 启动时 {@code NoSuchBeanDefinitionException}——
 * <b>编译与单测都发现不了，只有真正起服务才炸</b>。
 *
 * <p>与另外三个网关（{@code DefaultServiceConfigGateway} 等）保持同一套路：
 * {@link ConditionalOnMissingBean} 让 A5 的真实实现一到位就自动顶替本类。
 *
 * <p><b>为什么这里只记日志不抛异常</b>：凭证是流转的副作用，预约单本身已经落库。
 * 凭证没签发出来不该把「用户取消预约」回滚掉——那比「这单没有通行码」严重得多。
 * 但必须留WARN：缺码的用户到闸机前才发现，是运维从日志里发现而不是用户投诉的唯一机会。
 * 接入真实实现后本类不再生效，日志随之消失，这也是「已接管」的可观测信号。
 */
@Slf4j
@Component
@ConditionalOnMissingBean(CredentialGateway.class)
public class DefaultCredentialGateway implements CredentialGateway {

    @Override
    public void issue(Long orderId, String credentialType) {
        log.warn("凭证网关未接管，签发请求已忽略 orderId={} type={}", orderId, credentialType);
    }

    @Override
    public void revoke(Long orderId, String reason) {
        // 撤销没有补发风险，但仍要留痕：真实实现接管前「码是否已失效」无从查证
        log.warn("凭证网关未接管，撤销请求已忽略 orderId={} reason={}", orderId, reason);
    }

    @Override
    public void reissue(Long orderId, String credentialType, String reason) {
        // 重签最危险：旧码的有效期与新时间不匹配，不换码就会出现「拿着过期码进门」
        log.warn("凭证网关未接管，重签请求已忽略 orderId={} type={} reason={}", orderId, credentialType, reason);
    }
}
package org.flowengine.reservation.application.gateway;

import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.application.cmd.CredentialIssueCmd;
import org.flowengine.reservation.application.service.CredentialApplicationService;
import org.flowengine.reservation.domain.gateway.CredentialGateway;
import org.springframework.stereotype.Component;

/**
 * 凭证网关的真实实现：把运行域的签发/撤销/重签意图委托给凭证应用服务。
 * 20261007-chenweihua：联调期间网关一直是只打 warn 的空壳，订单支付确认后
 * fe_rsv_credential 始终为空，/qr/refresh 报「没有可用的通行凭证」——根因即此。
 *
 * <p><b>为什么放在 application 而不是 infrastructure</b>：模块依赖是
 * application → infrastructure 单向，凭证业务逻辑（{@link CredentialApplicationService}）
 * 在 application 层，基础设施模块反向引用会成 Maven 循环；网关端口定义在 domain，
 * 委托实现落在 application 与其他「默认实现」不同，是因为凭证的真实实现本就在本模块。
 *
 * <p>issuerId 传 null：网关调用发生在订单流转/支付确认等系统时机，无统一登录上下文；
 * 管理端手动补发走 {@code CredentialController}，由其补登录人。
 */
@Component
@RequiredArgsConstructor
public class CredentialGatewayDelegate implements CredentialGateway {

    private final CredentialApplicationService credentialService;

    @Override
    public void issue(Long orderId, String credentialType) {
        credentialService.issue(buildCmd(orderId, credentialType));
    }

    @Override
    public void revoke(Long orderId, String reason) {
        credentialService.revoke(orderId, reason, null);
    }

    /**
     * 重签 = 先按原原因撤销旧码，再签发新码。
     * {@code issue} 内部本就会把在用旧证作废，但那样审计里的撤销原因只会是 "manual"；
     * 显式先撤销一次（幂等），旧证的 revoke_reason 才能如实记录改约/重开等真实原因。
     */
    @Override
    public void reissue(Long orderId, String credentialType, String reason) {
        credentialService.revoke(orderId, reason, null);
        credentialService.issue(buildCmd(orderId, credentialType));
    }

    private static CredentialIssueCmd buildCmd(Long orderId, String credentialType) {
        CredentialIssueCmd cmd = new CredentialIssueCmd();
        cmd.setOrderId(orderId);
        cmd.setCredentialType(credentialType);
        return cmd;
    }
}

package org.flowengine.web.service.im;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.im.domain.repository.ImPolicyDecisionPort;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.flowengine.system.service.PolicyKernelActionPort;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 20261227-chenweihua：Im 应用层到既有 Policy Kernel / Action Mesh 的跨域适配器。
 *
 * <p>放在 flowengine-server（装配层）而非 im-application，以免 im-application 新增对
 * flowengine-system 的依赖边触发 ArchUnit M1/M2/M3；应用层只依赖 {@link ImPolicyDecisionPort}。
 * <p>不造第二套授权体系：{@link #decideRuntime} 直接委派 {@link PolicyKernelActionPort#decideRuntime}，
 * {@link #invokeAction} 直接委派 {@link ActionGatewayActionPort#invoke}，复用其 Manifest 权限、
 * Policy 一致性校验、Schema、requestKey 幂等、HITL、事件 Outbox 与调用审计。
 * <p>经典 REST 写动作沿用 {@code studio-rest:<userId>:<key>} 归属幂等键与 {@code studio-rest} caller，
 * 使 L2 动作的本人自确认可走网关既有受限自确认桥接；仍全程落 HITL 确认单与调用审计，不绕过闸门。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ImPolicyDecisionAdapter implements ImPolicyDecisionPort {

    private static final String REST_CALLER = "studio-rest";
    private static final String REST_PREFIX = REST_CALLER + ":";
    /** sys_action_invocation.request_key 列宽 varchar(128) 且网关校验上限 128。 */
    private static final int MAX_REQUEST_KEY_LENGTH = 128;

    private final PolicyKernelActionPort policyKernel;
    private final ActionGatewayActionPort actionGateway;

    @Override
    public Map<String, Object> decideRuntime(Map<String, Object> request) {
        return policyKernel.decideRuntime(request);
    }

    @Override
    public Map<String, Object> invokeAction(String actionCode, String requestKey,
                                            Map<String, Object> args, String caller) {
        String key = buildOwnedRequestKey(requestKey);
        Map<String, Object> payload = args == null ? new LinkedHashMap<>() : new LinkedHashMap<>(args);
        Map<String, Object> outcome = actionGateway.invoke(actionCode, null, payload, key,
                REST_CALLER, false, null, false);
        if (outcome != null && "PENDING_CONFIRMATION".equals(String.valueOf(outcome.get("status")))) {
            outcome = confirmAsCurrentUserAndReplay(actionCode, payload, key, outcome);
        }
        if (outcome == null || !"SUCCESS".equals(String.valueOf(outcome.get("status")))) {
            String status = outcome == null ? "NO_RESPONSE" : String.valueOf(outcome.get("status"));
            String reason = outcome == null ? "" : String.valueOf(outcome.getOrDefault("message", outcome.getOrDefault("code", "")));
            // 20261227-chenweihua：网关 DENY / 待确认不是业务成功，禁止以静默返回掩盖未执行写动作。
            throw new ServiceException("[IM_ACTION_" + status + "] " + actionCode + " " + reason);
        }
        Object result = outcome.get("result");
        return result instanceof Map<?, ?> rm ? asStringMap(rm) : Map.of();
    }

    /**
     * 20261227-chenweihua：经典 REST 由登录本人直接发起（非 Agent 自动执行），
     * 前端不弹 HITL 确认单；仅在网关生成待确认单后以当前用户身份确认，再凭同一 requestKey 重放。
     * 全程保留 HITL 确认单、调用单与 Outbox 事件；网关仅对本人归属键放行，不伪造成功。
     */
    private Map<String, Object> confirmAsCurrentUserAndReplay(String actionCode, Map<String, Object> args,
                                                              String key, Map<String, Object> pending) {
        Object hitlIdRaw = pending.get("hitlId");
        Object confirmCodeRaw = pending.get("confirmCode");
        if (hitlIdRaw == null || confirmCodeRaw == null) {
            return pending;
        }
        Long hitlId;
        try {
            hitlId = Long.valueOf(String.valueOf(hitlIdRaw));
        } catch (NumberFormatException e) {
            return pending;
        }
        try {
            actionGateway.confirm(hitlId, "APPROVE", LoginHelper.getUserId(), false);
        } catch (RuntimeException e) {
            log.warn("[ImPolicyDecisionAdapter] 经典 REST 本人确认未完成，保留待确认回执: action={}, hitlId={}, reason={}",
                    actionCode, hitlId, e.getMessage());
            return pending;
        }
        return actionGateway.invoke(actionCode, null, args, key, REST_CALLER, false,
                String.valueOf(confirmCodeRaw), false);
    }

    /** 20261227-chenweihua：幂等键带当前用户归属，令网关自确认可校验调用归属。 */
    private static String buildOwnedRequestKey(String externalKey) {
        Long userId = currentUserId();
        String prefix = userId == null ? REST_PREFIX : REST_PREFIX + userId + ":";
        String suffix = externalKey == null || externalKey.isBlank()
                ? UUID.randomUUID().toString() : externalKey.trim();
        String key = prefix + suffix;
        return key.length() <= MAX_REQUEST_KEY_LENGTH ? key : prefix + sha256(suffix);
    }

    private static Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    private static String sha256(String input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asStringMap(Map<?, ?> raw) {
        return (Map<String, Object>) raw;
    }
}

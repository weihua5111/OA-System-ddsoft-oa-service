package org.flowengine.studio.application.action;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Studio REST 兼容入口到 Action Gateway 的委派适配器。
 * <p>
 * 20261227-chenweihua：与 AI 原生 /action/invoke 共用同一执行器、幂等键、HITL 确认单、
 * Event Backbone Outbox 与调用审计链；caller 固定为 studio-rest、agent=false（传统页面不是 Agent）。
 * <p>
 * <b>幂等键归属</b>：REST 生成的 requestKey 带当前用户归属（{@code studio-rest:<userId>:<uuid|外部key>}），
 * 同一用户同 key 仍幂等重放，不同用户互不干扰。
 * <p>
 * <b>HITL 桥接</b>：现网 studio.* 写 Action 契约均为 L2/L3 且 requires_confirmation=true。
 * 传统编辑器保存是登录用户直接操作界面发起（非 Agent 自动执行），前端不会弹确认单；
 * 为满足「关闭 AI 时传统编辑器 100% 可用」，当调用方未显式传 confirmCode 且网关返回
 * PENDING_CONFIRMATION 时，本适配器以当前登录用户身份调用 {@link ActionGatewayActionPort#confirm}
 * 完成本次人工确认，再凭同一 requestKey + confirmCode 重放执行。全程仍落确认单、调用单与
 * Outbox 事件，不绕过网关、不直连领域服务；网关仅对本人的经典 REST 待确认单（同用户归属
 * 幂等键、非 L4、无需人工审批）放行受限自确认，其余仍按缺权限失败并如实返回原
 * PENDING_CONFIRMATION 回执，绝不伪造成功。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StudioWriteActionGatewayAdapter implements StudioWriteActionPort {

    static final String REST_CALLER = "studio-rest";
    private static final String REST_PREFIX = REST_CALLER + ":";
    private static final String EXECUTION_FAILED_PREFIX = "[ACTION_EXECUTION_FAILED] ";
    /** sys_action_invocation.request_key 列宽 varchar(128) 且网关校验上限 128。 */
    private static final int MAX_REQUEST_KEY_LENGTH = 128;

    private final ActionGatewayActionPort actionGateway;

    @Override
    public Map<String, Object> invoke(String actionCode, Map<String, Object> args, String requestKey,
                                      String confirmCode) {
        // 20261227-chenweihua：REST 幂等键带当前用户归属；未传外部 key 时由服务端生成，
        // 避免旧客户端复用固定键导致幂等冲突，并让同一用户的经典 REST 自确认可校验归属。
        String key = buildRequestKey(requestKey);
        String code = confirmCode == null || confirmCode.isBlank() ? null : confirmCode.trim();
        Map<String, Object> payload = args == null ? Map.of() : new LinkedHashMap<>(args);
        Map<String, Object> outcome = gatewayInvoke(actionCode, payload, key, code);
        if (code != null || outcome == null
                || !"PENDING_CONFIRMATION".equals(String.valueOf(outcome.get("status")))) {
            return outcome;
        }
        return confirmAsCurrentUserAndReplay(actionCode, payload, key, outcome);
    }

    private Map<String, Object> gatewayInvoke(String actionCode, Map<String, Object> args, String key,
                                              String confirmCode) {
        try {
            return actionGateway.invoke(actionCode, null, args, key, REST_CALLER, false, confirmCode, false);
        } catch (ServiceException e) {
            // 领域后置条件失败（如乐观锁冲突）被网关包装为 [ACTION_EXECUTION_FAILED] 前缀；
            // 传统 REST 需保持既有失败文案（前端按「其他会话 / 刷新后重试」识别冲突），
            // 失败审计与业务回滚仍由网关负责，此处只还原异常文案。
            throw unwrapExecutionFailure(e);
        }
    }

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
            log.warn("[StudioWriteAction] 经典 REST 自动确认未完成，保持待确认回执: action={}, hitlId={}, reason={}",
                    actionCode, hitlId, e.getMessage());
            return pending;
        }
        Map<String, Object> confirmed = gatewayInvoke(actionCode, args, key, String.valueOf(confirmCodeRaw));
        return confirmed == null ? pending : confirmed;
    }

    /**
     * 20261227-chenweihua：生成带用户归属的经典 REST 幂等键。
     * 无外部 key 时为 {@code studio-rest:<userId>:<uuid>}；有外部 key 时为
     * {@code studio-rest:<userId>:<key>}。总长超过 request_key 列宽/网关上限 128 时，
     * 保留用户前缀并把后缀替换为确定性 SHA-256（同 key 仍幂等、不同 key 不撞）。
     */
    static String buildRequestKey(String externalKey) {
        Long userId = currentUserId();
        String prefix = userId == null ? REST_PREFIX : REST_PREFIX + userId + ":";
        String suffix = externalKey == null || externalKey.isBlank()
                ? UUID.randomUUID().toString() : externalKey.trim();
        String key = prefix + suffix;
        if (key.length() <= MAX_REQUEST_KEY_LENGTH) {
            return key;
        }
        return prefix + sha256(suffix);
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

    private static ServiceException unwrapExecutionFailure(ServiceException e) {
        String message = e.getMessage();
        if (message != null && message.startsWith(EXECUTION_FAILED_PREFIX)) {
            String inner = message.substring(EXECUTION_FAILED_PREFIX.length());
            return e.getCode() == null ? new ServiceException(inner) : new ServiceException(inner, e.getCode());
        }
        return e;
    }
}

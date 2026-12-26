package org.flowengine.web.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.flowengine.system.service.D9IdentityActionPort;
import org.flowengine.system.service.D9MobileActionPort;
import org.flowengine.system.service.D9OpenPlatformActionPort;
import org.flowengine.system.service.D9PaymentActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * D9 治理域 4 条 Action 契约的执行器扩展（统一身份 / 移动端工作台 / 开放平台插件 / 支付订单）：
 * 只做参数归一化并委派既有确定性领域服务 {@code D9*ActionPort}。
 *
 * <p>约束：
 * <ul>
 *   <li>权限、Schema、风险、HITL、幂等、审计与事件 Outbox 均由 Action Gateway 闸门统一承担；</li>
 *   <li>本类不写 SQL、不改业务表、不吞异常、不伪造成功，领域服务返回值原样透传；</li>
 *   <li>Schema 未强制 requestKey 时生成 {@code "d9-<action>:<uuid>"} 作为幂等键。</li>
 * </ul>
 */
@Component
public class D9GovernanceActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "d9-identity-federation.create",
            "d9-mobile-workbench.create",
            "d9-open-platform.create",
            "d9-payment-governance.create");

    private final ObjectProvider<D9IdentityActionPort> identityPort;
    private final ObjectProvider<D9MobileActionPort> mobilePort;
    private final ObjectProvider<D9OpenPlatformActionPort> openPlatformPort;
    private final ObjectProvider<D9PaymentActionPort> paymentPort;

    public D9GovernanceActionExtension(ObjectProvider<D9IdentityActionPort> identityPort,
                                       ObjectProvider<D9MobileActionPort> mobilePort,
                                       ObjectProvider<D9OpenPlatformActionPort> openPlatformPort,
                                       ObjectProvider<D9PaymentActionPort> paymentPort) {
        this.identityPort = identityPort;
        this.mobilePort = mobilePort;
        this.openPlatformPort = openPlatformPort;
        this.paymentPort = paymentPort;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        String code = actionCode;
        return switch (code) {
            case "d9-identity-federation.create" -> require(identityPort, "D9IdentityActionPort").link(
                    reqText(code, a, "provider"), reqText(code, a, "externalId"), reqLong(code, a, "userId"),
                    reqText(code, a, "challengeId"), reqText(code, a, "code"), reqText(code, a, "secret"),
                    requestKey(code, a));
            case "d9-mobile-workbench.create" -> require(mobilePort, "D9MobileActionPort").ackSync(
                    reqText(code, a, "deviceId"), reqText(code, a, "syncCursor"), requestKey(code, a));
            case "d9-open-platform.create" -> require(openPlatformPort, "D9OpenPlatformActionPort").installPlugin(
                    reqText(code, a, "pluginCode"), reqText(code, a, "version"), reqText(code, a, "manifest"),
                    reqText(code, a, "signature"), reqText(code, a, "secret"), stringList(code, a, "scopes"),
                    requestKey(code, a));
            case "d9-payment-governance.create" -> require(paymentPort, "D9PaymentActionPort").createOrder(
                    reqText(code, a, "orderNo"), reqLong(code, a, "amountCents"), reqText(code, a, "channel"),
                    requestKey(code, a), optBool(code, a, "aiOriginated", true));
            default -> throw new IllegalArgumentException("[" + actionCode + "] 未支持的 D9 action");
        };
    }

    private static <T> T require(ObjectProvider<T> provider, String portName) {
        T port = provider == null ? null : provider.getIfAvailable();
        if (port == null) {
            throw new IllegalStateException("[D9_PORT_UNAVAILABLE] 领域端口未装配: " + portName);
        }
        return port;
    }

    private static boolean isMissing(Object v) {
        return v == null || (v instanceof String s && s.isBlank());
    }

    private static String optText(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (v == null) {
            return null;
        }
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    private static String reqText(String actionCode, Map<String, Object> a, String key) {
        String s = optText(a, key);
        if (s == null) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        return s;
    }

    private static Long optLong(String actionCode, Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[" + actionCode + "] 字段必须为数字: " + key, e);
        }
    }

    private static Long reqLong(String actionCode, Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        return optLong(actionCode, a, key);
    }

    private static int reqInt(String actionCode, Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[" + actionCode + "] 字段必须为数字: " + key, e);
        }
    }

    private static boolean optBool(String actionCode, Map<String, Object> a, String key, boolean defaultValue) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return defaultValue;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        if (v instanceof Number n) {
            int i = n.intValue();
            if (i == 1) {
                return true;
            }
            if (i == 0) {
                return false;
            }
        }
        String s = String.valueOf(v).trim();
        if ("true".equalsIgnoreCase(s) || "1".equals(s)) {
            return true;
        }
        if ("false".equalsIgnoreCase(s) || "0".equals(s)) {
            return false;
        }
        throw new IllegalArgumentException("[" + actionCode + "] 字段必须为布尔值: " + key);
    }

    /** scopes 同时兼容 JSON 数组（List）与逗号分隔字符串。 */
    private static List<String> stringList(String actionCode, Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        List<String> out = new ArrayList<>();
        if (v instanceof Collection<?> items) {
            for (Object item : items) {
                if (item == null) {
                    continue;
                }
                String s = String.valueOf(item).trim();
                if (!s.isEmpty()) {
                    out.add(s);
                }
            }
        } else if (v instanceof String s) {
            for (String part : s.split(",")) {
                String t = part.trim();
                if (!t.isEmpty()) {
                    out.add(t);
                }
            }
        } else {
            throw new IllegalArgumentException("[" + actionCode + "] 字段必须为字符串列表: " + key);
        }
        if (out.isEmpty()) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        return out;
    }

    private static String requestKey(String actionCode, Map<String, Object> a) {
        String key = optText(a, "requestKey");
        return key == null ? "d9-" + actionCode + ":" + UUID.randomUUID() : key;
    }
}

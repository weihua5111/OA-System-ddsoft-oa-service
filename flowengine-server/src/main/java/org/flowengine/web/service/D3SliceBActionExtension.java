package org.flowengine.web.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.system.service.D3DesktopSyncActionPort;
import org.flowengine.system.service.D3OfficeDocumentActionPort;
import org.flowengine.system.service.D3QueryDefinitionActionPort;
import org.flowengine.system.service.D3StudioAiGenActionPort;
import org.flowengine.system.service.D3StudioProjectActionPort;
import org.flowengine.system.service.D3TeableAppActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * D3 治理域（B 片）12 条规划态 Action 契约的执行器扩展：
 * 6 个领域能力端口 × save/act 两个动作码。
 *
 * <p>约束：
 * <ul>
 *   <li>只做参数归一化与委派，全部业务语义、事务、幂等、状态机、HITL 与审计由网关和
 *       既有确定性领域服务（{@code *ActionPort}）承担；本类不写 SQL、不改业务表。</li>
 *   <li>不吞异常、不伪造成功，领域服务返回值原样透传。</li>
 * </ul>
 */
@Component
public class D3SliceBActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "d30501.save", "d30501.act",
            "d30502.save", "d30502.act",
            "d30601.save", "d30601.act",
            "d30701.save", "d30701.act",
            "d30801.save", "d30801.act",
            "d30901.save", "d30901.act");

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final ObjectProvider<D3StudioProjectActionPort> studioProject;
    private final ObjectProvider<D3StudioAiGenActionPort> studioAiGen;
    private final ObjectProvider<D3TeableAppActionPort> teableApp;
    private final ObjectProvider<D3QueryDefinitionActionPort> queryDefinition;
    private final ObjectProvider<D3OfficeDocumentActionPort> officeDocument;
    private final ObjectProvider<D3DesktopSyncActionPort> desktopSync;

    public D3SliceBActionExtension(ObjectProvider<D3StudioProjectActionPort> studioProject,
                                   ObjectProvider<D3StudioAiGenActionPort> studioAiGen,
                                   ObjectProvider<D3TeableAppActionPort> teableApp,
                                   ObjectProvider<D3QueryDefinitionActionPort> queryDefinition,
                                   ObjectProvider<D3OfficeDocumentActionPort> officeDocument,
                                   ObjectProvider<D3DesktopSyncActionPort> desktopSync) {
        this.studioProject = studioProject;
        this.studioAiGen = studioAiGen;
        this.teableApp = teableApp;
        this.queryDefinition = queryDefinition;
        this.officeDocument = officeDocument;
        this.desktopSync = desktopSync;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        return switch (actionCode) {
            case "d30501.save" -> require(studioProject, actionCode).save(
                    requireBizKey(actionCode, a), payloadJson(actionCode, a), requestKey(a), aiOriginated(a));
            case "d30501.act" -> require(studioProject, actionCode).act(
                    requireId(actionCode, a), resolveActAction(actionCode, a, "rollback", Set.of("rollback")),
                    payloadJson(actionCode, a));
            case "d30502.save" -> require(studioAiGen, actionCode).save(
                    requireBizKey(actionCode, a), payloadJson(actionCode, a), requestKey(a), aiOriginated(a));
            case "d30502.act" -> require(studioAiGen, actionCode).act(
                    requireId(actionCode, a), resolveActAction(actionCode, a, "apply", Set.of("apply")),
                    payloadJson(actionCode, a));
            case "d30601.save" -> require(teableApp, actionCode).save(
                    requireBizKey(actionCode, a), payloadJson(actionCode, a), requestKey(a), aiOriginated(a));
            case "d30601.act" -> require(teableApp, actionCode).act(
                    requireId(actionCode, a), resolveActAction(actionCode, a, "addRecord", Set.of("addRecord")),
                    payloadJson(actionCode, a));
            case "d30701.save" -> require(queryDefinition, actionCode).save(
                    requireBizKey(actionCode, a), payloadJson(actionCode, a), requestKey(a), aiOriginated(a));
            case "d30701.act" -> require(queryDefinition, actionCode).act(
                    requireId(actionCode, a), resolveActAction(actionCode, a, "execute", Set.of("execute")),
                    payloadJson(actionCode, a));
            case "d30801.save" -> require(officeDocument, actionCode).save(
                    requireBizKey(actionCode, a), payloadJson(actionCode, a), requestKey(a), aiOriginated(a));
            case "d30801.act" -> require(officeDocument, actionCode).act(
                    requireId(actionCode, a), resolveActAction(actionCode, a, "callback", Set.of("callback")),
                    payloadJson(actionCode, a));
            case "d30901.save" -> require(desktopSync, actionCode).save(
                    requireBizKey(actionCode, a), payloadJson(actionCode, a), requestKey(a), aiOriginated(a));
            case "d30901.act" -> require(desktopSync, actionCode).act(
                    requireId(actionCode, a), resolveActAction(actionCode, a, "sync", Set.of("sync", "degrade")),
                    payloadJson(actionCode, a));
            default -> throw new IllegalArgumentException("[" + actionCode + "] 未支持的 action");
        };
    }

    private static <T> T require(ObjectProvider<T> provider, String actionCode) {
        T port = provider == null ? null : provider.getIfAvailable();
        if (port == null) {
            throw new IllegalStateException("[" + actionCode + "] 领域端口未装配");
        }
        return port;
    }

    private static String requireBizKey(String actionCode, Map<String, Object> a) {
        Object v = a.get("bizKey");
        if (v instanceof String s && !s.isBlank()) {
            return s;
        }
        throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: bizKey");
    }

    private static Long requireId(String actionCode, Map<String, Object> a) {
        Object v = a.get("id");
        if (v == null) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: id");
        }
        try {
            return new BigDecimal(String.valueOf(v).trim()).longValueExact();
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException("[" + actionCode + "] 字段必须为数字: id", e);
        }
    }

    private static String resolveActAction(String actionCode, Map<String, Object> a,
                                           String defaultAction, Set<String> allowed) {
        Object v = a.get("action");
        if (v == null) {
            return defaultAction;
        }
        String action = String.valueOf(v).trim();
        if (action.isEmpty()) {
            return defaultAction;
        }
        if (!allowed.contains(action)) {
            throw new IllegalArgumentException("[" + actionCode + "] 不支持的 action: " + action);
        }
        return action;
    }

    private static String payloadJson(String actionCode, Map<String, Object> a) {
        Object v = a.get("payloadJson");
        if (v == null) {
            return "{}";
        }
        if (v instanceof String s) {
            return s;
        }
        try {
            return MAPPER.writeValueAsString(v);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("[" + actionCode + "] payloadJson 无法序列化为 JSON", e);
        }
    }

    private static String requestKey(Map<String, Object> a) {
        Object v = a.get("requestKey");
        if (v == null) {
            return UUID.randomUUID().toString();
        }
        String key = String.valueOf(v).trim();
        return key.isEmpty() ? UUID.randomUUID().toString() : key;
    }

    private static boolean aiOriginated(Map<String, Object> a) {
        Object v = a.get("aiOriginated");
        if (v instanceof Boolean b) {
            return b;
        }
        if (v instanceof String s) {
            String t = s.trim();
            if ("true".equalsIgnoreCase(t)) {
                return true;
            }
            if ("false".equalsIgnoreCase(t)) {
                return false;
            }
        }
        return true;
    }
}

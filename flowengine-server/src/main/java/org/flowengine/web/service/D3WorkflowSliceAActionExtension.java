package org.flowengine.web.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.system.service.D3AvueConfigActionPort;
import org.flowengine.system.service.D3FormDesignActionPort;
import org.flowengine.system.service.D3FormFieldPermActionPort;
import org.flowengine.system.service.D3SuperFormInstanceActionPort;
import org.flowengine.system.service.D3WfAiOrchestrationActionPort;
import org.flowengine.system.service.D3WorkflowInstanceActionPort;
import org.flowengine.system.service.D3WorkflowModelActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * D3 治理域（A 片）15 条规划态 Action 契约的执行器扩展：
 * Workflow 模型/实例（5 条）+ 5 个治理切片的 save/act（10 条）。
 *
 * <p>约束：
 * <ul>
 *   <li>只做参数归一化与委派，全部业务语义、事务、幂等、状态机、HITL 与审计由网关和
 *       既有确定性领域服务（{@code *ActionPort}）承担；本类不写 SQL、不改业务表。</li>
 *   <li>不吞异常、不伪造成功，领域服务返回值原样透传。</li>
 * </ul>
 */
@Component
public class D3WorkflowSliceAActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "d30101.save", "d30101.publish",
            "d30102.start", "d30102.decide", "d30102.transfer",
            "d30103.save", "d30103.act",
            "d30201.save", "d30201.act",
            "d30202.save", "d30202.act",
            "d30301.save", "d30301.act",
            "d30401.save", "d30401.act");

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** guardAct 允许值（以各领域服务真实实现为准）。 */
    private static final Set<String> D30103_ACTIONS = Set.of("simulate", "publish");
    private static final Set<String> D30201_ACTIONS = Set.of("publish");
    private static final Set<String> D30202_ACTIONS = Set.of("export");
    private static final Set<String> D30301_ACTIONS = Set.of("collaborate");
    private static final Set<String> D30401_ACTIONS = Set.of("migrate", "rollback");

    private final ObjectProvider<D3WorkflowModelActionPort> workflowModel;
    private final ObjectProvider<D3WorkflowInstanceActionPort> workflowInstance;
    private final ObjectProvider<D3WfAiOrchestrationActionPort> wfAiOrchestration;
    private final ObjectProvider<D3FormDesignActionPort> formDesign;
    private final ObjectProvider<D3FormFieldPermActionPort> formFieldPerm;
    private final ObjectProvider<D3SuperFormInstanceActionPort> superFormInstance;
    private final ObjectProvider<D3AvueConfigActionPort> avueConfig;

    public D3WorkflowSliceAActionExtension(ObjectProvider<D3WorkflowModelActionPort> workflowModel,
                                           ObjectProvider<D3WorkflowInstanceActionPort> workflowInstance,
                                           ObjectProvider<D3WfAiOrchestrationActionPort> wfAiOrchestration,
                                           ObjectProvider<D3FormDesignActionPort> formDesign,
                                           ObjectProvider<D3FormFieldPermActionPort> formFieldPerm,
                                           ObjectProvider<D3SuperFormInstanceActionPort> superFormInstance,
                                           ObjectProvider<D3AvueConfigActionPort> avueConfig) {
        this.workflowModel = workflowModel;
        this.workflowInstance = workflowInstance;
        this.wfAiOrchestration = wfAiOrchestration;
        this.formDesign = formDesign;
        this.formFieldPerm = formFieldPerm;
        this.superFormInstance = superFormInstance;
        this.avueConfig = avueConfig;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        return switch (actionCode) {
            case "d30101.save" -> require(workflowModel, actionCode).save(
                    requireString(actionCode, a, "modelJson"),
                    requestKey(a),
                    boolArg(actionCode, a, "aiOriginated", true));
            case "d30101.publish" -> require(workflowModel, actionCode).publish(
                    requireLong(actionCode, a, "id"),
                    boolArg(actionCode, a, "aiOriginated", false));
            case "d30102.start" -> require(workflowInstance, actionCode).start(
                    startSpec(actionCode, a), requestKey(a));
            case "d30102.decide" -> decide(actionCode, a);
            case "d30102.transfer" -> require(workflowInstance, actionCode).transfer(
                    requireLong(actionCode, a, "id"),
                    requireLong(actionCode, a, "toUserId"));
            case "d30103.save" -> require(wfAiOrchestration, actionCode).save(
                    requireString(actionCode, a, "bizKey"), payloadJson(actionCode, a),
                    requestKey(a), boolArg(actionCode, a, "aiOriginated", true));
            case "d30103.act" -> require(wfAiOrchestration, actionCode).act(
                    requireLong(actionCode, a, "id"),
                    actAction(actionCode, a, "publish", D30103_ACTIONS),
                    payloadJson(actionCode, a));
            case "d30201.save" -> require(formDesign, actionCode).save(
                    requireString(actionCode, a, "bizKey"), payloadJson(actionCode, a),
                    requestKey(a), boolArg(actionCode, a, "aiOriginated", true));
            case "d30201.act" -> require(formDesign, actionCode).act(
                    requireLong(actionCode, a, "id"),
                    actAction(actionCode, a, "publish", D30201_ACTIONS),
                    payloadJson(actionCode, a));
            case "d30202.save" -> require(formFieldPerm, actionCode).save(
                    requireString(actionCode, a, "bizKey"), payloadJson(actionCode, a),
                    requestKey(a), boolArg(actionCode, a, "aiOriginated", true));
            case "d30202.act" -> require(formFieldPerm, actionCode).act(
                    requireLong(actionCode, a, "id"),
                    actAction(actionCode, a, "export", D30202_ACTIONS),
                    payloadJson(actionCode, a));
            case "d30301.save" -> require(superFormInstance, actionCode).save(
                    requireString(actionCode, a, "bizKey"), payloadJson(actionCode, a),
                    requestKey(a), boolArg(actionCode, a, "aiOriginated", true));
            case "d30301.act" -> require(superFormInstance, actionCode).act(
                    requireLong(actionCode, a, "id"),
                    actAction(actionCode, a, "collaborate", D30301_ACTIONS),
                    payloadJson(actionCode, a));
            case "d30401.save" -> require(avueConfig, actionCode).save(
                    requireString(actionCode, a, "bizKey"), payloadJson(actionCode, a),
                    requestKey(a), boolArg(actionCode, a, "aiOriginated", true));
            case "d30401.act" -> require(avueConfig, actionCode).act(
                    requireLong(actionCode, a, "id"),
                    actAction(actionCode, a, "migrate", D30401_ACTIONS),
                    payloadJson(actionCode, a));
            default -> throw new IllegalArgumentException("[" + actionCode + "] 未支持的 action");
        };
    }

    private Map<String, Object> decide(String actionCode, Map<String, Object> a) {
        Long id = requireLong(actionCode, a, "id");
        Object commentValue = a.get("comment");
        String comment = commentValue == null ? null : String.valueOf(commentValue);
        Object decisionValue = a.get("decision");
        String decision = decisionValue == null ? "" : String.valueOf(decisionValue).trim();
        if ("REJECT".equalsIgnoreCase(decision) || "拒绝".equals(decision)) {
            return require(workflowInstance, actionCode).reject(id, comment);
        }
        return require(workflowInstance, actionCode).approve(id, comment);
    }

    /** 按 D3WorkflowInstanceActionService#start 读取的 spec 字段组装入参。 */
    private static Map<String, Object> startSpec(String actionCode, Map<String, Object> a) {
        Map<String, Object> spec = new LinkedHashMap<>();
        putIfPresent(spec, a, "instanceKey");
        putIfPresent(spec, a, "modelKey");
        Object assignee = a.get("assignee");
        if (assignee != null && !String.valueOf(assignee).isBlank()) {
            spec.put("assignee", requireLong(actionCode, a, "assignee"));
        }
        putIfPresent(spec, a, "title");
        putIfPresent(spec, a, "nodesJson");
        putIfPresent(spec, a, "flowSvgXml");
        putIfPresent(spec, a, "printJson");
        return spec;
    }

    private static void putIfPresent(Map<String, Object> target, Map<String, Object> source, String key) {
        if (source.get(key) != null) {
            target.put(key, source.get(key));
        }
    }

    private static <T> T require(ObjectProvider<T> provider, String actionCode) {
        T port = provider == null ? null : provider.getIfAvailable();
        if (port == null) {
            throw new IllegalStateException("[" + actionCode + "] 领域端口未装配");
        }
        return port;
    }

    private static String requireString(String actionCode, Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (v == null || String.valueOf(v).trim().isEmpty()) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        return String.valueOf(v).trim();
    }

    private static Long requireLong(String actionCode, Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (v == null || (v instanceof String s && s.trim().isEmpty())) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        try {
            return new BigDecimal(String.valueOf(v).trim()).longValueExact();
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException("[" + actionCode + "] 字段必须为数字: " + key, e);
        }
    }

    private static boolean boolArg(String actionCode, Map<String, Object> a, String key, boolean defaultValue) {
        Object v = a.get(key);
        if (v == null) {
            return defaultValue;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        if (v instanceof String s) {
            String t = s.trim();
            if (t.isEmpty()) {
                return defaultValue;
            }
            if ("true".equalsIgnoreCase(t)) {
                return true;
            }
            if ("false".equalsIgnoreCase(t)) {
                return false;
            }
        }
        throw new IllegalArgumentException("[" + actionCode + "] 字段必须为布尔值: " + key);
    }

    private static String actAction(String actionCode, Map<String, Object> a,
                                    String defaultAction, Set<String> allowed) {
        Object v = a.get("action");
        String action = v == null ? "" : String.valueOf(v).trim();
        if (action.isEmpty()) {
            action = defaultAction;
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
            return s.isBlank() ? "{}" : s;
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
}

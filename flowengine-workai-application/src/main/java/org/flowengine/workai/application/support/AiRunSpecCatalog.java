package org.flowengine.workai.application.support;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Agent Runtime 的 spec 契约目录（只读）：spec/actions/&lt;code&gt;.json、spec/agents/&lt;agent&gt;.json、
 * spec/ui/*.json 与 input_schema 文件。与 ActionGatewayActionService 同源（相对工作目录 spec/ 或 ../spec/），
 * 避免运行期再引入第二套契约源。
 */
@Component
public class AiRunSpecCatalog {

    private final ObjectMapper mapper = new ObjectMapper();
    private final Path specDir;
    private final Map<String, ActionSpec> actionCache = new ConcurrentHashMap<>();
    private final Map<String, Object> missingActions = new ConcurrentHashMap<>();
    private final Map<String, AgentManifest> agentCache = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Object>> schemaCache = new ConcurrentHashMap<>();
    private final Map<String, Boolean> uiBindingCache = new ConcurrentHashMap<>();

    public AiRunSpecCatalog(@Value("${flowengine.workai.run.spec-dir:}") String specDirOverride) {
        this.specDir = resolveSpecDir(specDirOverride);
    }

    private static Path resolveSpecDir(String override) {
        List<Path> candidates = new ArrayList<>();
        if (override != null && !override.isBlank()) {
            candidates.add(Paths.get(override.trim()));
        }
        candidates.add(Paths.get("spec"));
        candidates.add(Paths.get("../spec"));
        for (Path p : candidates) {
            if (Files.isDirectory(p)) {
                return p.toAbsolutePath().normalize();
            }
        }
        return Paths.get("spec").toAbsolutePath().normalize();
    }

    public Path specDir() {
        return specDir;
    }

    /** Action 契约（spec/actions/&lt;code&gt;.json）；未登记返回 null。 */
    public ActionSpec action(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        ActionSpec cached = actionCache.get(code);
        if (cached != null) {
            return cached;
        }
        if (missingActions.containsKey(code)) {
            return null;
        }
        Path file = specDir.resolve("actions").resolve(code + ".json");
        if (!Files.isRegularFile(file)) {
            missingActions.put(code, Boolean.TRUE);
            return null;
        }
        Map<String, Object> raw = readMap(file);
        if (raw == null) {
            missingActions.put(code, Boolean.TRUE);
            return null;
        }
        ActionSpec spec = new ActionSpec(
                text(raw.get("action"), code),
                text(raw.get("version"), "1.0.0"),
                text(raw.get("display_name"), code),
                text(raw.get("business_definition"), ""),
                text(raw.get("capability_type"), "QUERY"),
                text(raw.get("risk"), text(raw.get("risk_level"), "L0")),
                bool(raw.get("requires_confirmation")),
                bool(raw.get("requires_human_approval")),
                bool(raw.get("agent_allowed")),
                bool(raw.get("dry_run")),
                text(raw.get("input_schema"), ""),
                text(raw.get("output_schema"), ""),
                strList(raw.get("events")));
        actionCache.put(code, spec);
        return spec;
    }

    /** Agent Manifest（spec/agents/&lt;agent&gt;.json）；未登记返回 null。 */
    public AgentManifest agent(String agent) {
        if (agent == null || agent.isBlank()) {
            return null;
        }
        AgentManifest cached = agentCache.get(agent);
        if (cached != null) {
            return cached;
        }
        Path file = specDir.resolve("agents").resolve(agent + ".json");
        if (!Files.isRegularFile(file)) {
            return null;
        }
        Map<String, Object> raw = readMap(file);
        if (raw == null) {
            return null;
        }
        Map<String, Object> budget = map(raw.get("budget"));
        AgentManifest manifest = new AgentManifest(
                text(raw.get("agent"), agent),
                text(raw.get("version"), "1.0.0"),
                text(raw.get("employee_id"), ""),
                text(raw.get("display_name"), agent),
                text(raw.get("mission"), ""),
                strList(raw.get("allowed_actions")),
                strList(raw.get("denied_actions")),
                text(raw.get("max_risk"), "L1"),
                strList(raw.get("requires_human_for")),
                intVal(budget.get("max_steps"), 12),
                intVal(budget.get("max_tokens_per_task"), 12000),
                doubleVal(budget.get("max_cost_cny_per_day"), 5.0),
                intVal(budget.get("max_duration_seconds"), 120),
                text(raw.get("eval_suite"), ""),
                text(raw.get("owner"), ""));
        agentCache.put(agent, manifest);
        return manifest;
    }

    /** 读取 Action 的输入 Schema（按 manifest 中 input_schema 相对路径）。 */
    public Map<String, Object> inputSchema(ActionSpec spec) {
        if (spec == null || spec.inputSchema() == null || spec.inputSchema().isBlank()) {
            return null;
        }
        return schema(spec.inputSchema());
    }

    public Map<String, Object> schema(String ref) {
        if (ref == null || ref.isBlank()) {
            return null;
        }
        return schemaCache.computeIfAbsent(ref, this::loadSchema);
    }

    private Map<String, Object> loadSchema(String ref) {
        String root = ref.startsWith("spec/") ? ref.substring(5) : ref;
        Path p = specDir.resolve(root);
        if (!Files.isRegularFile(p) && specDir.getParent() != null) {
            p = specDir.getParent().resolve(ref);
        }
        return Files.isRegularFile(p) ? readMap(p) : null;
    }

    /** 是否存在引用该 action 的 spec/ui 绑定（blocks 投影要求依据）。 */
    public boolean hasUiBinding(String capabilityId) {
        if (capabilityId == null || capabilityId.isBlank()) {
            return false;
        }
        return uiBindingCache.computeIfAbsent(capabilityId, id -> {
            Path uiDir = specDir.resolve("ui");
            if (!Files.isDirectory(uiDir)) {
                return false;
            }
            try (var stream = Files.list(uiDir)) {
                for (Path p : stream.filter(x -> x.getFileName().toString().endsWith(".json")).toList()) {
                    String body = Files.readString(p, StandardCharsets.UTF_8);
                    if (body.contains("\"" + id + "\"")) {
                        return true;
                    }
                }
            } catch (IOException ignore) {
                return false;
            }
            return false;
        });
    }

    /** 风险等级序（L0=0..L4=4；未知返回 9 以 fail-closed）。 */
    public static int riskRank(String risk) {
        if (risk == null) {
            return 9;
        }
        return switch (risk.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "L0" -> 0;
            case "L1" -> 1;
            case "L2" -> 2;
            case "L3" -> 3;
            case "L4" -> 4;
            default -> 9;
        };
    }

    private Map<String, Object> readMap(Path file) {
        try {
            String body = Files.readString(file, StandardCharsets.UTF_8);
            return mapper.readValue(body, new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception e) {
            return null;
        }
    }

    private static String text(Object v, String def) {
        if (v == null) {
            return def;
        }
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? def : s;
    }

    private static boolean bool(Object v) {
        return v instanceof Boolean b && b;
    }

    private static int intVal(Object v, int def) {
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return v == null ? def : Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static double doubleVal(Object v, double def) {
        if (v instanceof Number n) {
            return n.doubleValue();
        }
        try {
            return v == null ? def : Double.parseDouble(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    @SuppressWarnings("unchecked")
    private static List<String> strList(Object v) {
        if (!(v instanceof List<?> list)) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (Object o : list) {
            if (o != null) {
                out.add(String.valueOf(o));
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object v) {
        if (v instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : m.entrySet()) {
                out.put(String.valueOf(e.getKey()), e.getValue());
            }
            return out;
        }
        return Map.of();
    }

    public record ActionSpec(String code, String version, String displayName, String businessDefinition,
                             String capabilityType, String risk, boolean requiresConfirmation,
                             boolean requiresHumanApproval, boolean agentAllowed, boolean dryRun,
                             String inputSchema, String outputSchema, List<String> events) {
    }

    public record AgentManifest(String agent, String version, String employeeId, String displayName, String mission,
                                List<String> allowedActions, List<String> deniedActions, String maxRisk,
                                List<String> requiresHumanFor, int maxSteps, int maxTokensPerTask,
                                double maxCostCnyPerDay, int maxDurationSeconds, String evalSuite, String owner) {
    }
}

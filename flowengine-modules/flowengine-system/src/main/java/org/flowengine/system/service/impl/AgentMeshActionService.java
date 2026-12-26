package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysMeshAgent;
import org.flowengine.system.domain.SysMeshCollab;
import org.flowengine.system.mapper.SysMeshAgentMapper;
import org.flowengine.system.mapper.SysMeshCollabMapper;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.flowengine.system.service.AgentMeshActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Agent Mesh：发现匹配、交接、共享黑板 CAS、跳数防循环与跨 Agent 权限隔离。 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class AgentMeshActionService implements AgentMeshActionPort {

    private final SysMeshAgentMapper agentMapper;
    private final SysMeshCollabMapper collabMapper;
    private final ObjectMapper objectMapper;
    /** 交接必须真正执行目标 Action：统一走 Action 网关（Manifest/权限/Policy/风险/幂等/审计）。 */
    private final ActionGatewayActionPort actionGateway;

    /** 支持的协作场景：只允许使用 spec/mapping/action-capability.json 中已映射的真实能力码。 */
    private static final List<String> SUPPORTED_SCENARIOS = List.of("approval", "task", "meeting");

    @Override
    public Map<String, Object> registerAgent(Map<String, Object> body) {
        requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        String code = str(body.get("code"));
        if (code == null || code.isBlank()) throw new ServiceException("[MESH_CODE_REQUIRED]");
        SysMeshAgent existing = findAgent(tenantId, code);
        SysMeshAgent a = existing == null ? new SysMeshAgent() : existing;
        a.setTenantId(tenantId);
        a.setCode(code);
        a.setName(str(body.get("name")) == null ? code : str(body.get("name")));
        List<String> caps = list(body.get("capabilities"));
        List<String> perms = list(body.get("permissions"));
        // 与 D1-08-01 数字员工口径一致：禁止 * 通配，权限必须是显式能力码。
        if (caps.contains("*") || perms.contains("*")) {
            throw new ServiceException("[MESH_WILDCARD_FORBIDDEN] 能力与权限禁止使用 * 通配，必须显式声明能力码");
        }
        a.setCapabilities(write(caps));
        a.setPermissions(write(perms));
        a.setOwner(str(body.get("owner")) == null ? "platform" : str(body.get("owner")));
        a.setStatus(str(body.get("status")) == null ? "ACTIVE" : str(body.get("status")));
        a.setVersion(str(body.get("version")) == null ? "1.0.0" : str(body.get("version")));
        if (existing == null) { a.setCreatedAt(LocalDateTime.now()); agentMapper.insert(a); }
        else agentMapper.updateById(a);
        return agentView(a);
    }

    @Override
    public List<Map<String, Object>> discover(String capability, String action) {
        requireRead();
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysMeshAgent a : activeAgents()) {
            if (!"ACTIVE".equals(a.getStatus())) continue;
            if (capability != null && !capability.isBlank() && !parseList(a.getCapabilities()).contains(capability)) continue;
            // 能力匹配但无该动作权限的 Agent 仍然返回，并用 actionAllowed=false 显式标注（不静默丢弃）。
            Map<String, Object> m = agentView(a);
            m.put("matchedCapability", capability);
            m.put("actionAllowed", action == null || action.isBlank() || canPerform(a, action));
            out.add(m);
        }
        return out;
    }

    @Override
    public Map<String, Object> startCollab(String scenario, String goal, String initiator) {
        requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        if (goal == null || goal.isBlank()) throw new ServiceException("[MESH_GOAL_REQUIRED]");
        String sc = scenario == null ? "" : scenario.toLowerCase();
        if (!SUPPORTED_SCENARIOS.contains(sc)) {
            throw new ServiceException("[MESH_SCENARIO_UNSUPPORTED] 支持 " + String.join("/", SUPPORTED_SCENARIOS)
                + "；合同/工单域本轮无已映射能力码，不允许用虚构能力码编排");
        }
        ensureDefaultAgents(tenantId);
        SysMeshCollab c = new SysMeshCollab();
        c.setTenantId(tenantId);
        c.setScenario(sc);
        c.setGoal(goal);
        c.setStatus("RUNNING");
        c.setInitiatorAgent(initiator == null ? "orchestrator" : initiator);
        c.setCurrentAgent(c.getInitiatorAgent());
        c.setBlackboardJson(write(Map.of("items", new ArrayList<>(), "seenMessages", new ArrayList<>())));
        c.setVersion(0);
        c.setHops(0);
        c.setMaxHops(8);
        c.setPathJson("[]");
        c.setCorrelationId(UUID.randomUUID().toString());
        LocalDateTime now = LocalDateTime.now();
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        collabMapper.insert(c);
        List<Object[]> steps = switch (sc) {
            case "approval" -> List.of(
                new Object[]{"workflow.todo.list", "workflow.todo.list", "approver-agent"},
                new Object[]{"workflow.inst.detail", "workflow.inst.detail", "policy-agent"},
                new Object[]{"workflow.task.approve", "workflow.task.approve", "approver-agent"});
            case "task" -> List.of(
                new Object[]{"collab.task.list", "collab.task.list", "task-agent"},
                new Object[]{"collab.task.detail", "collab.task.detail", "task-agent"},
                new Object[]{"collab.task.status.update", "collab.task.status.update", "task-agent"});
            default -> List.of(
                new Object[]{"meeting.list", "meeting.list", "meeting-agent"},
                new Object[]{"meeting.detail", "meeting.detail", "meeting-agent"},
                new Object[]{"meeting.participant.list", "meeting.participant.list", "meeting-agent"});
        };
        for (Object[] st : steps) {
            String capability = String.valueOf(st[0]), action = String.valueOf(st[1]);
            String preferred = String.valueOf(st[2]);
            SysMeshAgent target = pickAgent(capability, action, preferred);
            if (target == null) {
                escalate(c, "no_capable_agent:" + capability);
                return getCollab(c.getCollabId());
            }
            // 入参必须符合目标动作的 input_schema（additionalProperties=false），
            // 不能把 goal/capability/agent 等编排元数据混进业务入参，否则网关按 ACTION_SCHEMA_INVALID 拒绝。
            Map<String, Object> payload = meshActionArgs(action, goal, c.getCollabId());
            if (!handoffInternal(c, target.getCode(), action, "msg_" + UUID.randomUUID(), payload)) {
                return getCollab(c.getCollabId());
            }
        }
        c.setStatus("SUCCEEDED");
        c.setResultJson(write(Map.of("scenario", sc, "goal", goal, "hops", c.getHops(), "agents", pathAgents(c))));
        touch(c);
        return getCollab(c.getCollabId());
    }

    @Override
    public Map<String, Object> getCollab(Long collabId) {
        requireRead();
        SysMeshCollab c = requireCollab(collabId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("collabId", c.getCollabId());
        m.put("scenario", c.getScenario());
        m.put("goal", c.getGoal());
        m.put("status", c.getStatus());
        m.put("initiatorAgent", c.getInitiatorAgent());
        m.put("currentAgent", c.getCurrentAgent());
        m.put("version", c.getVersion());
        m.put("hops", c.getHops());
        m.put("maxHops", c.getMaxHops());
        m.put("escalation", c.getEscalation());
        m.put("correlationId", c.getCorrelationId());
        m.put("path", parseList(c.getPathJson()));
        m.put("blackboard", parse(c.getBlackboardJson()));
        m.put("result", parse(c.getResultJson()));
        return m;
    }

    @Override
    public List<Map<String, Object>> listCollabs(String scenario) {
        requireRead();
        LambdaQueryWrapper<SysMeshCollab> q = new LambdaQueryWrapper<SysMeshCollab>()
            .eq(SysMeshCollab::getTenantId, TenantIsolationGuard.requireTenantId())
            .orderByDesc(SysMeshCollab::getCollabId).last("limit 50");
        if (scenario != null && !scenario.isBlank()) q.eq(SysMeshCollab::getScenario, scenario);
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysMeshCollab c : collabMapper.selectList(q)) out.add(getCollab(c.getCollabId()));
        return out;
    }

    @Override
    public Map<String, Object> handoff(Long collabId, Map<String, Object> body) {
        requireWrite();
        SysMeshCollab c = requireCollab(collabId);
        if (!"RUNNING".equals(c.getStatus())) throw new ServiceException("[MESH_NOT_RUNNING]");
        String from = str(body.get("fromAgent"));
        String to = str(body.get("toAgent"));
        String action = str(body.get("action"));
        String messageId = str(body.get("messageId"));
        if (from == null || to == null || action == null) throw new ServiceException("[MESH_HANDOFF_FIELDS_REQUIRED]");
        if (!Objects.equals(from, c.getCurrentAgent())) throw new ServiceException("[MESH_HANDOFF_WRONG_OWNER]");
        Integer expectedVersion = body.get("expectedVersion") == null ? null : Integer.valueOf(String.valueOf(body.get("expectedVersion")));
        if (expectedVersion != null && !Objects.equals(expectedVersion, c.getVersion())) {
            throw new ServiceException("[MESH_BLACKBOARD_CONFLICT] version mismatch");
        }
        if (!handoffInternal(c, to, action, messageId, body.get("payload") instanceof Map<?, ?> pm ? castMap(pm) : Map.of())) {
            return getCollab(collabId);
        }
        if (Boolean.TRUE.equals(body.get("final"))) {
            c.setStatus("SUCCEEDED");
            c.setResultJson(write(body.get("result") == null ? Map.of("action", action) : body.get("result")));
            touch(c);
        }
        return getCollab(collabId);
    }

    @Override
    public Map<String, Object> updateBlackboard(Long collabId, Map<String, Object> body) {
        requireWrite();
        SysMeshCollab c = requireCollab(collabId);
        Integer expected = body.get("expectedVersion") == null ? null : Integer.valueOf(String.valueOf(body.get("expectedVersion")));
        if (expected != null && !Objects.equals(expected, c.getVersion())) {
            throw new ServiceException("[MESH_BLACKBOARD_CONFLICT] version mismatch");
        }
        Map<String, Object> bb = parse(c.getBlackboardJson());
        if (body.get("patch") instanceof Map<?, ?> pm) pm.forEach((k, v) -> bb.put(String.valueOf(k), v));
        c.setBlackboardJson(write(bb));
        c.setVersion(c.getVersion() + 1);
        touch(c);
        Map<String, Object> out = getCollab(collabId);
        out.put("newVersion", c.getVersion());
        return out;
    }

    private boolean handoffInternal(SysMeshCollab c, String toCode, String action, String messageId, Map<String, Object> payload) {
        SysMeshAgent to = findAgent(c.getTenantId(), toCode);
        if (to == null || !"ACTIVE".equals(to.getStatus())) { escalate(c, "target_agent_unavailable"); return false; }
        if (!canPerform(to, action)) { escalate(c, "permission_denied:" + toCode + ":" + action); return false; }
        Map<String, Object> bb = parse(c.getBlackboardJson());
        List<Object> seen = new ArrayList<>(parseList(bb.get("seenMessages")));
        if (messageId != null && seen.contains(messageId)) return true; // 幂等去重
        if (c.getHops() >= c.getMaxHops()) { escalate(c, "loop_guard:max_hops"); return false; }
        List<Object> path = new ArrayList<>(parseList(c.getPathJson()));
        long sameEdge = path.stream().filter(p -> p instanceof Map<?, ?> pm
            && Objects.equals(str(pm.get("to")), toCode) && Objects.equals(str(pm.get("action")), action)).count();
        if (sameEdge >= 2) { escalate(c, "loop_guard:repeated_handoff"); return false; }
        // 真正执行目标 Action：走 Action 网关，未注册/无权限/Policy 拒绝一律升级人工，不允许只记边不执行。
        Map<String, Object> gw = executeTargetAction(c, to, action, messageId, payload);
        if ("FAILED".equals(String.valueOf(gw.get("status")))) {
            escalate(c, "gateway_denied:" + action + ":" + gw.get("code"));
            return false;
        }
        Map<String, Object> edge = new LinkedHashMap<>();
        edge.put("seq", c.getHops() + 1);
        edge.put("from", c.getCurrentAgent());
        edge.put("to", toCode);
        edge.put("action", action);
        edge.put("messageId", messageId);
        edge.put("status", "DONE");
        edge.put("executionMode", "DRY_RUN".equals(String.valueOf(gw.get("status"))) ? "dry-run" : "execute");
        edge.put("gatewayStatus", gw.get("status"));
        edge.put("gatewayCode", gw.get("code"));
        edge.put("invocationId", gw.get("invocationId"));
        path.add(edge);
        List<Object> items = new ArrayList<>(parseList(bb.get("items")));
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("messageId", messageId);
        item.put("agent", toCode);
        item.put("action", action);
        item.put("payload", payload);
        item.put("gateway", gw);
        items.add(item);
        bb.put("items", items);
        if (messageId != null) seen.add(messageId);
        bb.put("seenMessages", seen);
        c.setBlackboardJson(write(bb));
        c.setPathJson(write(path));
        c.setVersion(c.getVersion() + 1);
        c.setHops(c.getHops() + 1);
        c.setCurrentAgent(toCode);
        c.setUpdatedAt(LocalDateTime.now());
        collabMapper.updateById(c);
        return true;
    }

    /**
     * 交接即执行：payload.execute=true 时真实执行（走网关风险/HITL/幂等/审计），
     * 否则按 dry-run 只做 Manifest/权限/Policy/Schema 校验与影响预览。
     * 网关未装配或抛错一律如实返回 FAILED，由上层升级人工。
     */
    private Map<String, Object> executeTargetAction(SysMeshCollab c, SysMeshAgent to, String action,
                                                   String messageId, Map<String, Object> payload) {
        if (actionGateway == null) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("status", "FAILED");
            out.put("code", "MESH_GATEWAY_UNAVAILABLE");
            out.put("message", "Action 网关未装配，交接不允许只记录不执行");
            return out;
        }
        Map<String, Object> args = new LinkedHashMap<>(payload == null ? Map.of() : payload);
        Object executeFlag = args.remove("execute");
        boolean execute = Boolean.TRUE.equals(executeFlag);
        String requestKey = "mesh-" + c.getCollabId() + "-" + (messageId == null ? UUID.randomUUID() : messageId);
        try {
            Map<String, Object> r = actionGateway.invoke(action, null, args, requestKey,
                "agent-mesh:" + to.getCode(), true, null, !execute);
            return r == null ? Map.of("status", "FAILED", "code", "MESH_GATEWAY_EMPTY") : r;
        } catch (Exception e) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("status", "FAILED");
            out.put("code", "MESH_GATEWAY_ERROR");
            out.put("message", String.valueOf(e.getMessage()));
            return out;
        }
    }

    private void escalate(SysMeshCollab c, String reason) {
        c.setStatus("WAITING_HUMAN");
        c.setEscalation(reason);
        c.setResultJson(write(Map.of("escalation", "human_review", "reason", reason)));
        touch(c);
    }

    /**
     * 干跑编排入参：严格按目标动作契约的 input_schema 构造。
     * startCollab 阶段为 dry-run（只做 Manifest/权限/策略/Schema 预检、零副作用），
     * 尚无真实业务 ID，因此详情/动作类步骤使用带协作编号的字符串占位标识；
     * 真正执行需调用 handoff 并传 payload.execute=true 与真实入参。
     */
    private Map<String, Object> meshActionArgs(String action, String goal, Long collabId) {
        String ref = "mesh-" + collabId;
        String opinion = goal == null ? "" : goal;
        if (opinion.length() > 500) opinion = opinion.substring(0, 500);
        return switch (action) {
            case "workflow.todo.list", "collab.task.list", "meeting.list" -> Map.of("limit", 10);
            case "workflow.inst.detail" -> Map.of("instId", ref);
            case "workflow.task.approve" -> Map.of("taskId", ref, "opinion", opinion);
            case "collab.task.detail", "meeting.detail", "meeting.participant.list" -> Map.of("id", ref);
            case "collab.task.status.update" -> Map.of("id", ref, "status", 3, "reason", opinion);
            default -> Map.of();
        };
    }

    private SysMeshAgent pickAgent(String capability, String action, String preferredCode) {
        List<SysMeshAgent> all = activeAgents();
        if (preferredCode != null && !preferredCode.isBlank()) {
            for (SysMeshAgent a : all) {
                if (preferredCode.equals(a.getCode()) && "ACTIVE".equals(a.getStatus())
                    && parseList(a.getCapabilities()).contains(capability) && canPerform(a, action)) return a;
            }
        }
        for (SysMeshAgent a : all) {
            if ("ACTIVE".equals(a.getStatus()) && parseList(a.getCapabilities()).contains(capability) && canPerform(a, action)) return a;
        }
        return null;
    }

    private boolean canPerform(SysMeshAgent a, String action) {
        if (action == null || action.isBlank()) return false;
        // 不再接受 * 通配：权限必须是显式能力码（与 D1-08-01 数字员工权限上限口径一致）。
        return parseList(a.getPermissions()).contains(action);
    }

    private void ensureDefaultAgents(String tenantId) {
        seed(tenantId, "approver-agent", "审批数字员工",
            List.of("workflow.todo.list", "workflow.inst.detail", "workflow.task.approve"),
            List.of("workflow.todo.list", "workflow.inst.detail", "workflow.task.approve"));
        seed(tenantId, "policy-agent", "策略数字员工",
            List.of("workflow.inst.detail", "workflow.initiated.list"),
            List.of("workflow.inst.detail", "workflow.initiated.list"));
        seed(tenantId, "task-agent", "任务协管数字员工",
            List.of("collab.task.list", "collab.task.detail", "collab.task.status.update"),
            List.of("collab.task.list", "collab.task.detail", "collab.task.status.update"));
        seed(tenantId, "meeting-agent", "会议数字员工",
            List.of("meeting.list", "meeting.detail", "meeting.participant.list"),
            List.of("meeting.list", "meeting.detail", "meeting.participant.list"));
    }

    private void seed(String tenantId, String code, String name, List<String> caps, List<String> perms) {
        if (findAgent(tenantId, code) != null) return;
        SysMeshAgent a = new SysMeshAgent();
        a.setTenantId(tenantId); a.setCode(code); a.setName(name);
        a.setCapabilities(write(caps)); a.setPermissions(write(perms));
        a.setOwner("platform"); a.setStatus("ACTIVE"); a.setVersion("1.0.0"); a.setCreatedAt(LocalDateTime.now());
        agentMapper.insert(a);
    }

    private List<String> pathAgents(SysMeshCollab c) {
        List<String> out = new ArrayList<>();
        for (Object p : parseList(c.getPathJson())) if (p instanceof Map<?, ?> m && m.get("to") != null) out.add(String.valueOf(m.get("to")));
        return out;
    }

    private SysMeshAgent findAgent(String tenantId, String code) {
        return agentMapper.selectOne(new LambdaQueryWrapper<SysMeshAgent>()
            .eq(SysMeshAgent::getTenantId, tenantId).eq(SysMeshAgent::getCode, code).last("limit 1"));
    }

    private List<SysMeshAgent> activeAgents() {
        return agentMapper.selectList(new LambdaQueryWrapper<SysMeshAgent>()
            .eq(SysMeshAgent::getTenantId, TenantIsolationGuard.requireTenantId()).orderByAsc(SysMeshAgent::getAgentId));
    }

    private SysMeshCollab requireCollab(Long id) {
        SysMeshCollab c = collabMapper.selectOne(new LambdaQueryWrapper<SysMeshCollab>()
            .eq(SysMeshCollab::getCollabId, id).eq(SysMeshCollab::getTenantId, TenantIsolationGuard.requireTenantId()));
        if (c == null) throw new ServiceException("[MESH_COLLAB_NOT_FOUND]");
        return c;
    }

    private Map<String, Object> agentView(SysMeshAgent a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("agentId", a.getAgentId()); m.put("code", a.getCode()); m.put("name", a.getName());
        m.put("capabilities", parseList(a.getCapabilities())); m.put("permissions", parseList(a.getPermissions()));
        m.put("owner", a.getOwner()); m.put("status", a.getStatus()); m.put("version", a.getVersion());
        return m;
    }

    private void touch(SysMeshCollab c) { c.setUpdatedAt(LocalDateTime.now()); collabMapper.updateById(c); }
    private String str(Object o) { return o == null ? null : String.valueOf(o); }
    @SuppressWarnings("unchecked") private Map<String, Object> castMap(Map<?, ?> m) { return (Map<String, Object>) m; }
    private List<String> list(Object o) {
        List<String> out = new ArrayList<>();
        if (o instanceof List<?> l) l.forEach(x -> out.add(String.valueOf(x)));
        return out;
    }
    private Map<String, Object> parse(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try { Map<String, Object> m = objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {}); return m == null ? new LinkedHashMap<>() : m; }
        catch (Exception e) { return new LinkedHashMap<>(); }
    }
    private List<Object> parseList(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try { List<Object> l = objectMapper.readValue(json, new TypeReference<ArrayList<Object>>() {}); return l == null ? new ArrayList<>() : l; }
        catch (Exception e) { return new ArrayList<>(); }
    }
    private List<Object> parseList(Object o) { return o instanceof List<?> l ? new ArrayList<>(l) : new ArrayList<>(); }
    private String write(Object o) { try { return objectMapper.writeValueAsString(o); } catch (Exception e) { return "{}"; } }
    private LoginUser requireRead() { return require("system:config:list"); }
    private LoginUser requireWrite() { return require("system:config:edit"); }
    private LoginUser require(String p) {
        LoginUser u = LoginHelper.getLoginUser();
        if (u == null || u.getUserId() == null) throw new ServiceException("[MESH_FORBIDDEN] 未登录");
        if (!LoginHelper.isSuperAdmin(u.getUserId()) && (u.getMenuPermission() == null || !u.getMenuPermission().contains(p))) {
            throw new ServiceException("[MESH_FORBIDDEN] 缺少权限: " + p);
        }
        TenantIsolationGuard.requireTenantId();
        return u;
    }
}
package org.flowengine.workai.application.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * AI 能力调用的<b>契约预检</b>（W0-01 契约-运行时合轨的接线第一步）。
 *
 * <p><b>要解决的问题</b>：AI 引擎（{@code AiChatEngine} 工具循环、MCP、嵌入令牌）执行能力时走的是
 * {@code WaCapabilityHandler} → {@code OaActionGateway} 的具名方法，<b>完全绕过</b>契约层
 * （{@code spec/actions} 的权限 / agent_allowed / Schema / 风险分级）。因此
 * {@code OaActionGateway#invokeAction} 长期<b>零业务调用点</b>——契约写了 110 份，AI 实际调用却一条也不经它。
 * 这种「接口建好了但没有调用点」的状态比「接口没建好」更隐蔽：门禁看不出问题，运行时也没有任何契约校验。
 *
 * <p><b>为什么先做预检而不是直接改执行路径</b>：能力入参形状（capability schema）与动作契约入参
 * （action input_schema）并不保证等价，执行器当前也只接了 4 个写动作码；直接切执行路径会在没有真机
 * 冒烟（W0-05，本轮无模型凭据）的情况下改动 AI 写操作链路，风险不可控。因此本类只做
 * <b>零副作用的契约预检</b>：以 {@code dryRun=true} 调用 {@code invokeAction}，拿到契约层的真实判定
 * （权限、agent_allowed、Schema、风险等级）并留痕，<b>不改变任何执行行为</b>。
 *
 * <p><b>预检为什么零副作用</b>：{@code ActionGatewayActionService#invoke} 在权限 / agent_allowed /
 * Schema 校验之后、HITL 闸门与执行器委派之前就返回 {@code dryRunResult}，不写幂等记录、不落审计表、
 * 不调用领域服务。预检使用独立的 {@code shadow:} 请求键命名空间，不会与真实调用的幂等键冲突。
 *
 * <p><b>不静默掩盖</b>：任何异常（无登录态、契约未注册、网关未装配）都记为 {@code UNAVAILABLE}
 * 并打印日志，<b>绝不吞掉</b>；未映射的能力记为 {@code UNMAPPED} 并计数，便于门禁与运维看到真实覆盖率。
 */
@Component
public class AiContractPrecheck {

    private static final Logger log = LoggerFactory.getLogger(AiContractPrecheck.class);

    /** 映射表缓存有效期：与契约层 spec 缓存同量级，避免每次调用读盘。 */
    private static final long MAPPING_TTL_MS = 60_000L;

    /** 预检结论。status 取值见 {@link #STATUS_*}。 */
    public record Verdict(String status, String capability, String action, String code, String message) {
    }

    public static final String STATUS_OFF = "OFF";
    public static final String STATUS_UNMAPPED = "UNMAPPED";
    public static final String STATUS_OK = "PRECHECK_OK";
    public static final String STATUS_DENIED = "PRECHECK_DENIED";
    public static final String STATUS_UNAVAILABLE = "UNAVAILABLE";

    private final ObjectProvider<OaActionGateway> gateways;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** ON（默认）/ OFF。关掉只影响预检，不影响能力执行。 */
    @Value("${workai.contract.precheck:ON}")
    private String mode = "ON";

    private volatile Map<String, String> capabilityToAction = Map.of();
    private volatile long loadedAt = 0L;

    private final ConcurrentHashMap<String, AtomicLong> counters = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public AiContractPrecheck(ObjectProvider<OaActionGateway> gateways) {
        this.gateways = gateways;
    }

    /**
     * 对一次能力调用做契约预检。<b>永不抛异常</b>：预检失败不得影响能力本身。
     *
     * @param ctx            能力上下文（租户 / 用户 / 部门 / runId）
     * @param capabilityCode 运行时能力码，例如 {@code task.create}
     * @param args           本次调用入参
     */
    public Verdict precheck(CapabilityContext ctx, String capabilityCode, Map<String, Object> args) {
        try {
            if (!"ON".equalsIgnoreCase(mode)) {
                return count(new Verdict(STATUS_OFF, capabilityCode, null, null, null));
            }
            String action = mapping().get(capabilityCode);
            if (action == null) {
                return count(new Verdict(STATUS_UNMAPPED, capabilityCode, null, null,
                        "该能力码在 spec/mapping/action-capability.json 中没有对应动作契约"));
            }
            OaActionGateway gateway = gateways.getIfAvailable();
            if (gateway == null) {
                return count(new Verdict(STATUS_UNAVAILABLE, capabilityCode, action, "GATEWAY_MISSING",
                        "OaActionGateway 未装配，无法预检"));
            }
            if (ctx == null || ctx.userId() == null) {
                return count(new Verdict(STATUS_UNAVAILABLE, capabilityCode, action, "NO_IDENTITY",
                        "缺少操作人身份，无法预检"));
            }

            // 独立请求键命名空间：预检不得与真实调用的幂等键冲突。
            String requestKey = "shadow:" + (ctx.runId() == null ? "-" : ctx.runId()) + ":" + capabilityCode
                    + ":" + sequence.incrementAndGet();

            Map<String, Object> result = gateway.invokeAction(ctx.tenantId(), ctx.userId(), action, null,
                    args == null ? Map.of() : args, requestKey, true, null, Boolean.TRUE);

            String status = result == null ? null : String.valueOf(result.get("status"));
            if ("DRY_RUN".equals(status)) {
                return count(new Verdict(STATUS_OK, capabilityCode, action, null,
                        "契约校验通过（权限/agent_allowed/Schema），风险等级 " + result.get("risk")));
            }
            String code = result == null ? null : String.valueOf(result.get("code"));
            String message = result == null ? null : String.valueOf(result.get("message"));
            return count(new Verdict(STATUS_DENIED, capabilityCode, action, code, message));
        } catch (Exception e) {
            // 预检不得影响主流程：无登录态、契约未注册、网关异常都只记录，不抛出。
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            log.warn("[契约预检] capability={} 预检不可用：{}", capabilityCode, msg);
            return count(new Verdict(STATUS_UNAVAILABLE, capabilityCode, null, "PRECHECK_ERROR", msg));
        }
    }

    /** 预检计数快照，供运维与门禁查看真实契约覆盖率。 */
    public Map<String, Long> stats() {
        Map<String, Long> out = new LinkedHashMap<>();
        counters.forEach((k, v) -> out.put(k, v.get()));
        return out;
    }

    /** 当前映射条数（未映射能力码会走 UNMAPPED 分支）。 */
    public int mappedCount() {
        return mapping().size();
    }

    private Verdict count(Verdict verdict) {
        counters.computeIfAbsent(verdict.status(), k -> new AtomicLong()).incrementAndGet();
        if (STATUS_DENIED.equals(verdict.status()) || STATUS_UNMAPPED.equals(verdict.status())) {
            log.info("[契约预检] capability={} action={} status={} code={} message={}",
                    verdict.capability(), verdict.action(), verdict.status(), verdict.code(), verdict.message());
        }
        return verdict;
    }

    private Map<String, String> mapping() {
        long now = System.currentTimeMillis();
        Map<String, String> current = capabilityToAction;
        if (now - loadedAt < MAPPING_TTL_MS && !current.isEmpty()) {
            return current;
        }
        synchronized (this) {
            if (now - loadedAt < MAPPING_TTL_MS && !capabilityToAction.isEmpty()) {
                return capabilityToAction;
            }
            Map<String, String> loaded = loadMapping();
            capabilityToAction = loaded;
            loadedAt = now;
            return loaded;
        }
    }

    private Map<String, String> loadMapping() {
        for (Path path : List.of(Path.of("spec/mapping/action-capability.json"),
                Path.of("../spec/mapping/action-capability.json"))) {
            if (!Files.isRegularFile(path)) {
                continue;
            }
            try {
                JsonNode root = objectMapper.readTree(path.toFile());
                JsonNode mappings = root.get("mappings");
                if (mappings == null || !mappings.isArray()) {
                    continue;
                }
                Map<String, String> out = new LinkedHashMap<>();
                for (JsonNode node : mappings) {
                    JsonNode action = node.get("action");
                    JsonNode capability = node.get("capability_code");
                    if (action != null && capability != null && !action.asText().isBlank()
                            && !capability.asText().isBlank()) {
                        out.put(capability.asText(), action.asText());
                    }
                }
                if (!out.isEmpty()) {
                    return out;
                }
            } catch (Exception e) {
                log.warn("[契约预检] 读取映射表失败 {}：{}", path, e.getMessage());
            }
        }
        // 读不到映射表时返回空表：所有能力都会被记为 UNMAPPED（可见），而不是假装已映射。
        log.warn("[契约预检] 未找到 spec/mapping/action-capability.json，全部能力将记为 UNMAPPED");
        return Map.of();
    }
}

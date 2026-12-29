package org.flowengine.system.service;

import java.util.Map;

/**
 * Action Manifest 网关端口（D1-03-01 / D1-03-02）：
 * 能力目录的唯一运行时来源为 spec/actions/*.json 与 sys_action_definition 激活版本。
 * 统一承担注册/发现/版本/Schema 校验/五级风险/HITL/幂等/补偿/审计，不承载业务规则。
 */
public interface ActionGatewayActionPort {

    /** 注册或新增一个 Action Manifest 版本（严格校验 L0~L4、确认/审批、幂等、Schema）。 */
    Map<String, Object> register(String actionCode, String version, Map<String, Object> manifest);

    /** 激活指定版本（同 code 旧版本置为 INACTIVE，仅保留一个 ACTIVE）。 */
    Map<String, Object> activate(String actionCode, String version);

    /** 能力目录发现：按 agent 可调用性、风险等级、能力类型过滤。 */
    Map<String, Object> discover(String agentAllowed, String risk, String capabilityType);

    /** 查询单个 Action Manifest（不传 version 时取 ACTIVE 版本）。 */
    Map<String, Object> manifest(String actionCode, String version);

    /**
     * 统一调用入口：身份/权限 → Manifest → Schema → 幂等 → 五级风险/HITL → 执行 → 审计。
     * dryRun=true 时仅做校验与影响预览，不产生业务副作用、不落业务幂等记录。
     */
    Map<String, Object> invoke(String actionCode, String version, Map<String, Object> args,
                               String requestKey, String caller, boolean agent,
                               String confirmCode, Boolean dryRun);

    /**
     * Agent Run 已获服务端确认/审批记录后的统一调用入口：与 {@link #invoke} 相同的身份/权限/Policy/
     * agent_allowed/Schema/幂等/执行/Outbox/审计闸门，但以服务端确认记录
     * （{@code WaRunConfirmationPort}）取代网关自身 sys_action_hitl 确认单；
     * 端口未装配或记录不匹配一律返回 ACTION_APPROVAL_REQUIRED（fail-closed）。
     */
    Map<String, Object> invokeRunConfirmed(String actionCode, String version, Map<String, Object> args,
                                           String requestKey, String caller, boolean agent,
                                           String runCode, String stepId, String proposalId,
                                           String idempotencyKey, Boolean dryRun);

    /** HITL 确认 / 人工审批 / 双人复核状态推进。 */
    Map<String, Object> confirm(Long hitlId, String decision, Long approverId, boolean dualReview);

    /**
     * 基于 manifest.compensation 对已执行调用发起补偿。
     * 调用单只存参数摘要（不落 PII），因此 args 必须由调用方回传原调用入参并通过摘要校验；
     * 缺参或摘要不一致一律拒绝，不猜测参数。
     */
    Map<String, Object> compensate(Long invocationId, Map<String, Object> args);

    /** 调用审计查询（参数/结果仅存摘要，不含 PII）。 */
    Map<String, Object> audit(String actionCode, Integer limit);

    /** 网关自身开销统计（E-PERF 网关开销 <10% 的观测口径）。 */
    Map<String, Object> stats();
}

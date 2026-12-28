package org.flowengine.im.domain.repository;

import java.util.Map;

/**
 * 20261227-chenweihua：IM 授权决策与 Action Mesh 调用端口。
 *
 * <p>应用层只依赖本端口，由 flowengine-server 的适配器委派既有 Policy Kernel 与 Action Gateway，
 * 避免 im-application 新增对 flowengine-system 或 infrastructure 的跨域依赖边（M1/M2/M3）。
 * 写操作必须经 {@link #invokeAction} 落 requestKey 幂等、HITL、事件 Outbox 与调用审计，
 * 不能只做 {@link #decideRuntime} 后直连业务写入。
 */
public interface ImPolicyDecisionPort {

    /**
     * 运行时 Policy Kernel 决策（自动写 sys_policy_decision_log）。
     * request 至少包含 action、resourceType、resourceId、permission、facts。
     *
     * @return 决策结果；调用方须对 decision=DENY 抛 ServiceException
     */
    Map<String, Object> decideRuntime(Map<String, Object> request);

    /**
     * 经 Action Mesh 执行写动作，绑定 requestKey 幂等、Policy 判定、HITL 与事件 Outbox。
     *
     * @param actionCode 已登记在 spec/actions 的 Action 编码
     * @param requestKey 调用方生成的幂等键
     * @param args       Action 入参
     * @param caller     调用方标识（经典 REST 固定为 studio-rest 以复用网关本人自确认契约）
     * @return 网关 SUCCESS 回执中的 result
     */
    Map<String, Object> invokeAction(String actionCode, String requestKey, Map<String, Object> args, String caller);
}

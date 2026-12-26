package org.flowengine.web.service;

import java.util.Map;

/**
 * Action 执行器扩展点：{@link OaActionGatewayImpl#execute} 的标准 switch 未命中时，
 * 按 actionCode 委派给实现了本接口的领域扩展 Bean。
 *
 * <p>约束：
 * <ul>
 *   <li>每个实现只声明自己负责的一组 actionCode，{@link #supports(String)} 必须精确匹配；</li>
 *   <li>实现内部必须委派既有确定性领域服务（{@code *ActionPort} / 领域 Service），不得直写业务表；</li>
 *   <li>权限、Schema、风险、HITL、幂等、审计与事件 Outbox 均由 Action Gateway 闸门统一承担。</li>
 * </ul>
 */
public interface ActionExecutorExtension {

    /** 是否负责执行该 actionCode。 */
    boolean supports(String actionCode);

    /**
     * 执行 action（仅在网关闸门已放行后调用）。
     *
     * @param actionCode 契约动作码
     * @param args       已通过 Schema 校验的入参（非 null）
     * @param tenantId   当前租户
     * @param userId     当前员工ID
     * @return 领域服务返回结果
     */
    Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId);
}

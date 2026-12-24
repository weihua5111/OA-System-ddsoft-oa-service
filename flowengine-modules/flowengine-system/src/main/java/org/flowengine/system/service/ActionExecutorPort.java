package org.flowengine.system.service;

import java.util.Map;

/**
 * Action 执行器端口（D1-03-01）：由 OaActionGatewayImpl 提供实现，
 * 将已通过 Manifest/Schema/风险/HITL/幂等闸门的调用分派到确定性领域应用服务。
 */
public interface ActionExecutorPort {

    /** 执行已注册 Action；返回业务结果，禁止在此直接拼接业务表 SQL。 */
    Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId);

    /** 执行补偿 Action（对应 manifest.compensation）。 */
    Map<String, Object> compensate(String compensationCode, Map<String, Object> args, String tenantId, Long userId);
}

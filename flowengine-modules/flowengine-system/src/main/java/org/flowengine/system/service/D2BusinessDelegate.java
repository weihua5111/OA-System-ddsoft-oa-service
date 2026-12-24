package org.flowengine.system.service;

import java.util.Map;

/**
 * D2 真双轨业务委派端口：由 server 聚合层实现，委派到既有确定性领域服务。
 *
 * <p>system 层只做权限/租户/幂等/安全闸门与 AI 侧投影审计；真实业务状态变更
 * 全部经由本端口落到既有领域服务，保证 AI 入口与传统入口同源、零回归。
 */
public interface D2BusinessDelegate {

    /** 委派一次真实业务动作，返回领域服务结果；action 为语义化动作码。 */
    Map<String, Object> execute(String action, String tenantId, Long actorId, Map<String, Object> args);
}

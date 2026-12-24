package org.flowengine.system.service;

import java.util.List;
import java.util.Map;

/** 运维 Action 与 AI 诊断端口。 */
public interface OpsGovernanceActionPort {
    void forceLogout(String tokenId);
    Map<String, Object> diagnose();
    List<Map<String, Object>> listAuditEvents();
}
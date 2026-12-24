package org.flowengine.system.service;

import java.util.List;
import java.util.Map;

/** Policy Kernel 端口：DSL 版本/双审批/冲突检测/决策日志/能力令牌/RBAC 兼容。 */
public interface PolicyKernelActionPort {
    Map<String, Object> createDraft(String code, String version, Integer priority, String effect,
                                    Map<String, Object> dsl);
    Map<String, Object> submit(String code, String version);
    Map<String, Object> approve(String code, String version);
    Map<String, Object> rollback(String code, String version);
    List<Map<String, Object>> conflicts();
    Map<String, Object> test(String code, String version, Map<String, Object> facts);
    Map<String, Object> decide(Map<String, Object> request);
    List<Map<String, Object>> decisions(String action, Long subjectId);
    Map<String, Object> verifyToken(String token, String action, String resourceId);
    Map<String, Object> rbacCheck(String permission, Map<String, Object> resource);
    Map<String, Object> fieldMask(List<String> fields);
}
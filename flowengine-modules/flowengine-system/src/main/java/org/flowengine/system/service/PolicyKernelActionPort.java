package org.flowengine.system.service;

import org.flowengine.common.core.domain.model.LoginUser;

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
    /** 运行时授权决策（任意已登录用户可调用，无需配置管理权限）；同样写入决策日志。 */
    Map<String, Object> decideRuntime(Map<String, Object> request);

    /**
     * 网关热路径专用：调用方已解析出登录用户，直接复用，避免同一次调用内重复读取会话（Redis）。
     * 默认回退到 {@link #decideRuntime(Map)}，实现类可覆盖以省掉一次会话读取。
     */
    default Map<String, Object> decideRuntime(Map<String, Object> request, LoginUser user) {
        return decideRuntime(request);
    }
    List<Map<String, Object>> decisions(String action, Long subjectId);
    Map<String, Object> verifyToken(String token, String action, String resourceId);
    Map<String, Object> rbacCheck(String permission, Map<String, Object> resource);
    /** 运行时 RBAC 兼容校验（仅要求登录），供 Action Gateway 与 Policy 判定做一致性核对。 */
    Map<String, Object> rbacCheckRuntime(String permission, Map<String, Object> resource);

    /** 网关热路径专用：复用调用方已解析的登录用户，语义与 {@link #rbacCheckRuntime(String, Map)} 一致。 */
    default Map<String, Object> rbacCheckRuntime(String permission, Map<String, Object> resource, LoginUser user) {
        return rbacCheckRuntime(permission, resource);
    }
    Map<String, Object> fieldMask(List<String> fields);
    /** 运行时字段脱敏（仅要求登录），供 Action Gateway 应用 Policy obligations.maskFields。 */
    Map<String, Object> fieldMaskRuntime(List<String> fields);
}
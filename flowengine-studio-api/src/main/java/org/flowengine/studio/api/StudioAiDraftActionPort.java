package org.flowengine.studio.api;

import java.util.Map;

/**
 * Studio AI 草稿写操作的统一 Action 网关端口。
 * REST 兼容入口必须经此端口委派，与 AI 原生写路径共用同一
 * Policy、幂等、HITL、Event Backbone Outbox 与调用审计链，不得直连领域服务。
 */
public interface StudioAiDraftActionPort {

    /** 委派 studio.ai.draft.apply，返回 Action Gateway 完整调用结果；confirmCode 用于 HITL 确认后重放同一请求。 */
    Map<String, Object> apply(String draftId, Integer revision, String versionLabel, String requestKey, String confirmCode);

    /** 委派 studio.ai.draft.rollback，返回 Action Gateway 完整调用结果；confirmCode 用于 HITL 确认后重放同一请求。 */
    Map<String, Object> rollback(String draftId, String requestKey, String confirmCode);
}

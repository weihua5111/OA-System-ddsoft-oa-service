package org.flowengine.system.service;

import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.domain.SysD2NoticePolicy;

import java.util.List;
import java.util.Map;

/** D2-07-01 真双轨能力端口：公告/制度发布与版本（docCode 维度受控记录 + request_key 幂等）。 */
public interface D2NoticeActionPort {

    List<SysD2AiProjection> query(String status);

    /** 租户维度查询 sys_d2_notice_policy 受控记录（D2-07-01 业务真相源）。 */
    List<SysD2NoticePolicy> queryPolicies(String status);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey);

    Map<String, Object> publishPolicy(String title, String version, String content, String requestKey);

    /** 状态流转：DRAFT/PENDING_REVIEW/ACTIVE/ARCHIVED（跨租户拒绝）。 */
    Map<String, Object> transition(Long id, String targetStatus);

    /**
     * 受控写入 sys_d2_notice_policy：由 D2BusinessDelegate 的 notice.publish 委派调用。
     * 本方法只持久化政策记录，不再回调委派器，避免递归。
     */
    Map<String, Object> applyPolicy(String operation, String bizKey, String title, String content,
                                    String payloadJson, String requestKey);
}

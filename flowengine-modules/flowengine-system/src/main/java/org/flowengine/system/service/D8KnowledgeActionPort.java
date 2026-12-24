package org.flowengine.system.service;

import org.flowengine.system.domain.SysD8KnowledgeGovernance;

import java.util.List;
import java.util.Map;

/** D8 知识治理能力端口（摘要草稿、来源登记、过期标记、权限内检索）。 */
public interface D8KnowledgeActionPort {

    Map<String, Object> draft(String knowledgeType, String sourceId, String title, String aiSummary, String requestKey);

    Map<String, Object> register(String knowledgeType, String sourceId, String sourceVersion,
                                 String visibility, String sourceTrace, String requestKey);

    Map<String, Object> expire(Long id, String reason, String requestKey);

    List<SysD8KnowledgeGovernance> query(String knowledgeType, String status, String keyword);
}

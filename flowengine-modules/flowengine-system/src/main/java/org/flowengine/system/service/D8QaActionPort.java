package org.flowengine.system.service;

import org.flowengine.system.domain.SysD8QaGovernance;

import java.util.List;
import java.util.Map;

/** D8 问答治理能力端口（AI 草稿、重复检测、采纳与悬赏结算）。 */
public interface D8QaActionPort {

    Map<String, Object> draft(Long questionId, String content, String requestKey);

    Map<String, Object> adopt(Long questionId, Long answerId, int bountyPoints, String requestKey);

    Map<String, Object> duplicateCheck(Long questionId, String content);

    List<SysD8QaGovernance> query(Long questionId, String status);
}

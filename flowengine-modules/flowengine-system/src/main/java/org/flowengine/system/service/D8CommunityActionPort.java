package org.flowengine.system.service;

import org.flowengine.system.domain.SysD8CommunityGovernance;

import java.util.List;
import java.util.Map;

/** D8 社区治理能力端口（审核、申诉、积分审计、查询）。 */
public interface D8CommunityActionPort {

    Map<String, Object> moderate(String subjectType, Long subjectId, String decision, String reason, String requestKey);

    Map<String, Object> appeal(Long subjectId, String reason, String requestKey);

    Map<String, Object> adjustPoints(Long actorId, int pointsDelta, String reason, String requestKey);

    List<SysD8CommunityGovernance> query(String subjectType, String status);
}

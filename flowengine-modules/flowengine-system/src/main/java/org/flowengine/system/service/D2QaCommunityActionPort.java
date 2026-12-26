package org.flowengine.system.service;

import org.flowengine.system.domain.SysD2AiProjection;

import java.util.List;
import java.util.Map;

/** D2-10-01 真双轨能力端口。 */
public interface D2QaCommunityActionPort {

    List<SysD2AiProjection> query(String status);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey);

    Map<String, Object> aiAnswer(String title, String content, Long categoryId, String requestKey);
}

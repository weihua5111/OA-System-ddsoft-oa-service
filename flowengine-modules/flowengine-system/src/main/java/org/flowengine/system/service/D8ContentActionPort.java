package org.flowengine.system.service;

import org.flowengine.system.domain.SysD8ContentGovernance;

import java.util.List;
import java.util.Map;

/** D8 内容中心治理能力端口（草稿、人工审核、查询）。 */
public interface D8ContentActionPort {

    Map<String, Object> draft(String contentType, String title, String summary, String tags,
                              String columnCode, String requestKey, boolean aiOriginated);

    Map<String, Object> review(Long id, String decision, String auditNote, boolean aiOriginated);

    List<SysD8ContentGovernance> query(String contentType, String status, String columnCode);
}

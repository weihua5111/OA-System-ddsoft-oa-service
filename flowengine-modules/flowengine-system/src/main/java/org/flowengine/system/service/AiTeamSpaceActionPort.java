package org.flowengine.system.service;

import java.util.List;
import java.util.Map;

/** 团队空间与模板分享协作端口。 */
public interface AiTeamSpaceActionPort {

    List<Map<String, Object>> spaces();
    Map<String, Object> createSpace(Map<String, Object> body);
    Map<String, Object> updateSpace(Long spaceId, Map<String, Object> body);
    void deleteSpace(Long spaceId);

    List<Map<String, Object>> members(Long spaceId);
    Map<String, Object> addMember(Long spaceId, Map<String, Object> body);
    void removeMember(Long spaceId, Long userId);

    List<Map<String, Object>> templates(Long spaceId, String category);
    Map<String, Object> createTemplate(Long spaceId, Map<String, Object> body);
    Map<String, Object> updateTemplate(Long templateId, Map<String, Object> body);
    void deleteTemplate(Long templateId);
    Map<String, Object> publishTemplate(Long templateId);
    Map<String, Object> archiveTemplate(Long templateId);

    Map<String, Object> shareTemplate(Long templateId, Map<String, Object> body);
    Map<String, Object> revokeShare(Long templateId);
    Map<String, Object> resolveShared(String token);
    Map<String, Object> copyToSpace(String token, Long targetSpaceId);

    List<Map<String, Object>> market(String category, String keyword);
}

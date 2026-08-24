package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImGroupMember;

import java.util.List;

public interface ImGroupMemberRepository {
    Object save(Object member);
    ImGroupMember save(ImGroupMember member);
    List<ImGroupMember> findByGroupId(String groupId);
    void delete(Long id);
    void deleteByGroupIdAndUserId(String groupId, Long userId);
    Long countByGroupId(String groupId);
    boolean existsInGroup(String groupId, Long userId);
    void quitGroup(String groupId, Long userId);
}

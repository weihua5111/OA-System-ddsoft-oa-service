package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImGroup;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;

import java.util.List;
import java.util.Optional;

public interface ImGroupRepository {
    ImGroup save(ImGroup group);
    Optional<ImGroup> findById(String groupId);
    List<ImGroup> findByIds(List<String> groupIds);
    List<ImGroup> findByUserId(Long userId);
    List<ImGroup> findByCreateUser(String userId);
    List<ImGroup> findByMember(String userId);
    void deleteById(String groupId);
    void disband(String groupId);
    void update(ImGroup group);
    void updateMemberCount(String groupId, int delta);
    List<ImGroupMember> findMembersByGroupId(String groupId);
    List<ImGroupMember> findMemberByUserId(String userId);
    void addMember(String groupId, ImGroupMember member);
    void removeMember(String groupId, String userId);
    boolean isMember(String groupId, String userId);
}

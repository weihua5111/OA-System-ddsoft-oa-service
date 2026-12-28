package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImGroup;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;

import java.util.List;
import java.util.Optional;

/**
 * IM 群组仓储接口
 *
 */
public interface GroupRepository {

    Optional<ImGroup> findById(String groupId);

    List<ImGroup> findByIds(List<String> groupIds);

    List<ImGroup> findByOwnerId(Long ownerId);

    List<ImGroup> findByCreateUser(String userId);

    List<ImGroup> findByMember(String userId);

    ImGroup save(ImGroup group);

    /** 20261227-chenweihua：已存在群只能走 UPDATE，避免把更新误写为 INSERT 撞主键唯一约束。 */
    void update(ImGroup group);

    void deleteById(String groupId);

    void disband(String groupId);

    // ---- 成员管理 ----

    List<ImGroupMember> findMembers(String groupId);

    List<ImGroupMember> findMembersByGroupId(String groupId);

    List<ImGroupMember> findMemberByUserId(String userId);

    void addMember(String groupId, ImGroupMember member);

    void removeMember(String groupId, String userId);

    boolean isMember(String groupId, String userId);
}

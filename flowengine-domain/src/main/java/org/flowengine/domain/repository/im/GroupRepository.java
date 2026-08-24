package org.flowengine.domain.repository.im;

import org.flowengine.domain.model.im.aggregate.Group;
import org.flowengine.domain.model.im.aggregate.GroupMember;

import java.util.List;
import java.util.Optional;

/**
 * IM 群组仓储接口
 *
 * @author ChenWeihua
 */
public interface GroupRepository {

    Optional<Group> findById(String groupId);

    List<Group> findByIds(List<String> groupIds);

    List<Group> findByCreateUser(String userId);

    List<Group> findByMember(String userId);

    Group save(Group group);

    void deleteById(String groupId);

    void disband(String groupId);

    // ---- 成员管理 ----

    List<GroupMember> findMembersByGroupId(String groupId);

    List<GroupMember> findMemberByUserId(String userId);

    void addMember(String groupId, GroupMember member);

    void removeMember(String groupId, String userId);

    boolean isMember(String groupId, String userId);
}

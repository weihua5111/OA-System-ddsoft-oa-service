package org.flowengine.im.domain.service;

import org.flowengine.im.domain.model.aggregate.ImGroup;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;

import java.util.List;
import java.util.Optional;

/**
 * IM群组领域服务接口
 * 定义群组相关的核心业务逻辑
 *
 * @author 陈伟华
 */
public interface ImGroupDomainService {

    ImGroup createGroup(String groupName, String groupAvatar, String groupNum,
                       String creatorUserId, String creatorUserName,
                       String creatorAvatar, String tenantId);

    Optional<ImGroup> getGroupById(String groupId);

    void updateGroup(String groupId, String groupName, String groupAvatar, String operatorUserId);

    void disbandGroup(String groupId, String operatorUserId);

    List<ImGroupMember> getGroupMembers(String groupId);

    void addMember(String groupId, String userId, String userName,
                  String userAvatar, String operatorUserId);

    void removeMember(String groupId, String targetUserId, String operatorUserId);

    void setMemberPosition(String groupId, String userId, String position, String operatorUserId);

    void setMemberMute(String groupId, String userId, boolean isMute, String operatorUserId);

    List<ImGroup> getUserGroups(String userId);

    ImGroup getGroupAppConfig(String groupId);

    void updateGroupApps(String groupId, String appListJson, String apps,
                        boolean start, String operatorUserId);
}

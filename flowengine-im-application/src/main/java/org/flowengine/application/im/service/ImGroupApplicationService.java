package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.GroupDTO;

import java.util.List;

/**
 * 群组管理应用服务接口（DDD Application 层）
 * 封装群组相关业务逻辑：创建群、获取群信息、成员管理、禁言等
 *
 * @author 陈伟华
 */
public interface ImGroupApplicationService {

    String createGroup(String groupName, String memberIds);

    GroupDTO getGroupInfo(String groupId);

    List<GroupDTO.GroupMemberDTO> getGroupMembers(String groupId);

    /**
     * 系统内部解析群成员 ID（无登录鉴权），优先缓存；供推送/未读落库等异步路径使用。
     */
    List<String> resolveMemberIds(String groupId);

    void updateGroup(String groupId, String name, String avatar);

    int appendGroupUser(String groupId, String addIds, String addIdNames);

    int deleteGroupUser(String groupId, String userId);

    void setGroupRole(String groupId, String userIds, String position);

    List<GroupDTO> getMyGroups();

    List<GroupDTO.GroupMemberDTO> getAddGroupUserList();

    void muteMember(String groupId, String userId, boolean mute);

    void disbandGroup(String groupId);

    GroupDTO getGroupById(String groupId, Long userId);

    void deleteGroup(String groupId, Long userId);

    List<GroupDTO.GroupMemberDTO> getAppendGroupUser(String groupId);

    void leaveGroup(String groupId);
}

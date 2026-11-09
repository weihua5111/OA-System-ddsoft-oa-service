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

    /**
     * 创建群聊。
     *
     * @param groupName   群名称
     * @param memberIds   成员ID（逗号分隔）
     * @param appListJson 群应用JSON（新建群时选择的应用，可为空）
     * @param folderId    群文件夹ID（可为空）
     * @param folderName  群文件夹名称（可为空）
     */
    String createGroup(String groupName, String memberIds, String appListJson, String folderId, String folderName);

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

    /**
     * 20261109-chenweihua：转让群主。
     * <p>仅当前群主可操作；新群主必须是群成员。转让后新群主角色为群主，原群主降为普通成员，
     * 保证一个群任何时刻只有一个群主（im_group.create_user 与 im_group_member.position 同时更新）。
     *
     * @param groupId    群ID
     * @param newOwnerId 新群主用户ID
     */
    void transferOwner(String groupId, String newOwnerId);

    /**
     * 20261109-chenweihua：开启/关闭全员禁言。
     * <p>仅群主可操作；开启后普通成员不能发言，群主和管理员不受限制。
     *
     * @param groupId  群ID
     * @param allMuted true 开启，false 关闭
     */
    void setAllMuted(String groupId, boolean allMuted);

    List<GroupDTO> getMyGroups();

    List<GroupDTO.GroupMemberDTO> getAddGroupUserList();

    void muteMember(String groupId, String userId, boolean mute);

    void disbandGroup(String groupId);

    GroupDTO getGroupById(String groupId, Long userId);

    void deleteGroup(String groupId, Long userId);

    List<GroupDTO.GroupMemberDTO> getAppendGroupUser(String groupId);

    void leaveGroup(String groupId);

    /**
     * 20261106-chenweihua：@所有人权限判定（仅群主或管理员可@所有人）。
     * 发送链路已有明确操作者 ID，故按显式 userId 判定，不依赖 Sa-Token 上下文，
     * 便于异步/桥接路径复用同一口径。
     */
    boolean canMentionAll(String groupId, String userId);
}

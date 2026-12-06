package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.GroupDTO;
import org.flowengine.application.im.dto.GroupInviteDTO;

import java.util.List;

/**
 * 群组管理应用服务接口（DDD Application 层）
 * 封装群组相关业务逻辑：创建群、获取群信息、成员管理、禁言等
 *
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
     * 转让群主。
     * <p>仅当前群主可操作；新群主必须是群成员。转让后新群主角色为群主，原群主降为普通成员，
     * 保证一个群任何时刻只有一个群主（im_group.create_user 与 im_group_member.position 同时更新）。
     *
     * @param groupId    群ID
     * @param newOwnerId 新群主用户ID
     */
    void transferOwner(String groupId, String newOwnerId);

    /**
     * 开启/关闭全员禁言。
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
     * @所有人权限判定（仅群主或管理员可@所有人）。
     * 发送链路已有明确操作者 ID，故按显式 userId 判定，不依赖 Sa-Token 上下文，
     * 便于异步/桥接路径复用同一口径。
     */
    boolean canMentionAll(String groupId, String userId);

    /**
     * 生成（或复用）群邀请链接。
     * <p>仅群主/管理员可操作；群已存在有效邀请时直接返回那一条，
     * 保证群主多次打开二维码看到的链接一致。
     *
     * @param groupId 群ID
     * @return 邀请链接信息（token + 群资料 + 有效期）
     */
    GroupInviteDTO createGroupInvite(String groupId);

    /**
     * 查看邀请信息（扫码/打开链接后、确认入群前展示）。
     * <p>不要求已是群成员，但链接必须有效（未过期、未用尽）且群未解散。
     *
     * @param token 邀请令牌
     */
    GroupInviteDTO getGroupInviteInfo(String token);

    /**
     * 凭邀请令牌加入群聊（幂等：已是成员直接返回群信息）。
     *
     * @param token 邀请令牌
     * @return 入群后的群信息，供前端直接打开该群会话
     */
    GroupInviteDTO joinGroupByInvite(String token);
}

package org.flowengine.im.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.im.domain.model.value.GroupPosition;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM群组成员实体
 * 管理群组成员关系
 *
 * @author 陈伟华
 */
@TableName("im_group_member")
public class ImGroupMember implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId
    private String id;
    private String groupId;
    private String userId;
    private String userName;
    private String avatar;
    private String nickname;
    private Long deptId;
    private String deptName;

    /**
     * 成员角色，落库到 {@code role} 列。
     *
     * <p>20261016-chenweihua：统一口径为单词 {@code owner/admin/member}。
     * 此前本类对外暴露两套互不兼容的表示——{@link #getRole()} 吐 "owner/admin/member"，
     * 而 {@code GroupPosition.fromCode} 只认 "1/2/3"，任何一端写、另一端读都会退化成
     * 普通成员（群主会被静默降级）。现在 role 是唯一权威，position 改为由它派生。</p>
     */
    private String role;

    private String joinType;
    private LocalDateTime joinTime;
    private LocalDateTime lastSpeakTime;
    private Integer speakCount;
    private LocalDateTime muteEndTime;
    private String isInGroup;
    private String isRead;
    private String lastReadMessageId;
    private Integer unreadCount;
    private String extData;
    private String delFlag;
    private LocalDateTime createTime;

    /**
     * 租户编号。
     * <p>
     * 20261017-chenweihua：原先本聚合没有这个字段，而线上 {@code im_group_member.tenant_id}
     * 是 {@code NOT NULL DEFAULT '000000'}。写路径靠 MP 租户拦截器补列，但拦截器在
     * 「无登录态且表不在 strict-tables 清单」时会直接放行不补 —— 那条路径下
     * 群成员会落进默认租户，而该租户用户随后按真实租户查 {@code selectByGroupId} 查不到
     * 自己刚建的群，表现为群列表凭空消失。
     * <p>
     * 与 {@code ImUserPublicKeyPO} 的处理保持一致：实体显式带出该列，由应用层赋值，
     * 不依赖拦截器的兜底行为。
     */
    private String tenantId;

    public ImGroupMember() {}

    public static ImGroupMember join(String groupId, String userId, String userName, String userAvatar, GroupPosition position) {
        ImGroupMember member = new ImGroupMember();
        member.groupId = groupId;
        member.userId = userId;
        member.userName = userName;
        member.avatar = userAvatar;
        member.setPosition(position);
        member.joinTime = LocalDateTime.now();
        member.isInGroup = "1";
        member.joinType = "join";
        return member;
    }

    public boolean isDeleteType() {
        return "1".equals(delFlag) || "true".equalsIgnoreCase(delFlag);
    }

    public String getUserId() { return userId; }
    public String getUserName() { return userName; }

    /**
     * 取领域角色值对象，由 {@link #role} 派生。
     * 存量数据可能残留 GroupPosition 的 "1/2/3" 口径，这里一并兼容。
     */
    public GroupPosition getPosition() {
        return switch (role == null ? "member" : role) {
            case "owner", "1" -> GroupPosition.OWNER;
            case "admin", "2" -> GroupPosition.ADMIN;
            default -> GroupPosition.MEMBER;
        };
    }

    public String getRole() {
        return role == null ? "member" : role;
    }

    /** 写入角色。未识别的一律按普通成员处理，避免脏值被当成高权限。 */
    public void setRole(String role) {
        this.role = switch (role == null ? "member" : role) {
            case "owner", "1" -> "owner";
            case "admin", "2" -> "admin";
            default -> "member";
        };
    }

    public void setPosition(GroupPosition position) {
        this.role = position == GroupPosition.OWNER ? "owner"
                : position == GroupPosition.ADMIN ? "admin" : "member";
    }

    public boolean isEstoppel() {
        if (muteEndTime == null) return false;
        return LocalDateTime.now().isBefore(muteEndTime);
    }

    public void mute(LocalDateTime until) {
        this.muteEndTime = until;
    }

    public void unmute() {
        this.muteEndTime = null;
    }

    public void quit() {
        this.isInGroup = "0";
    }

    public void rejoin() {
        this.isInGroup = "1";
        this.joinTime = LocalDateTime.now();
    }

    public void setAsAdmin() {
        this.role = "admin";
    }

    public String getId() { return id; }
    public String getGroupId() { return groupId; }
    public String getAvatar() { return avatar; }
    public String getNickname() { return nickname; }
    public Long getDeptId() { return deptId; }
    public String getDeptName() { return deptName; }
    public String getJoinType() { return joinType; }
    public LocalDateTime getJoinTime() { return joinTime; }
    public LocalDateTime getLastSpeakTime() { return lastSpeakTime; }
    public Integer getSpeakCount() { return speakCount; }
    public LocalDateTime getMuteEndTime() { return muteEndTime; }
    public String getIsInGroup() { return isInGroup; }
    public String getIsRead() { return isRead; }
    public String getLastReadMessageId() { return lastReadMessageId; }
    public Integer getUnreadCount() { return unreadCount; }
    public String getExtData() { return extData; }
    public String getDelFlag() { return delFlag; }

    public void setId(String id) { this.id = id; }
    public void setGroupId(String groupId) { this.groupId = groupId; }
    public void setUserId(String userId) { this.userId = userId; }
    public void setUserName(String userName) { this.userName = userName; }
    public void setAvatar(String avatar) { this.avatar = avatar; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
    public void setJoinType(String joinType) { this.joinType = joinType; }
    public void setJoinTime(LocalDateTime joinTime) { this.joinTime = joinTime; }
    public void setLastSpeakTime(LocalDateTime lastSpeakTime) { this.lastSpeakTime = lastSpeakTime; }
    public void setSpeakCount(Integer speakCount) { this.speakCount = speakCount; }
    public void setMuteEndTime(LocalDateTime muteEndTime) { this.muteEndTime = muteEndTime; }
    public void setIsInGroup(String isInGroup) { this.isInGroup = isInGroup; }
    public void setIsRead(String isRead) { this.isRead = isRead; }
    public void setLastReadMessageId(String lastReadMessageId) { this.lastReadMessageId = lastReadMessageId; }
    public void setUnreadCount(Integer unreadCount) { this.unreadCount = unreadCount; }
    public void setExtData(String extData) { this.extData = extData; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    /**
     * 设置删除类型（兼容 application 层调用）
     * @param isDeleted true 表示已删除
     */
    public void setDeleteType(boolean isDeleted) {
        this.delFlag = isDeleted ? "1" : "0";
    }
}
